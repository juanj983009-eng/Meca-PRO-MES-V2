package com.mecapro.mes.quality.application;

import com.mecapro.mes.execution.domain.OperationExecution;
import com.mecapro.mes.execution.domain.OperationExecutionStatus;
import com.mecapro.mes.execution.infrastructure.OperationExecutionRepository;
import com.mecapro.mes.identity.domain.User;
import com.mecapro.mes.identity.infrastructure.UserRepository;
import com.mecapro.mes.production.domain.Hp;
import com.mecapro.mes.production.domain.HpStatus;
import com.mecapro.mes.production.domain.Operation;
import com.mecapro.mes.production.domain.OperationStatus;
import com.mecapro.mes.production.infrastructure.HpRepository;
import com.mecapro.mes.production.infrastructure.OperationRepository;
import com.mecapro.mes.quality.application.dto.*;
import com.mecapro.mes.quality.application.exception.*;
import com.mecapro.mes.quality.domain.*;
import com.mecapro.mes.quality.domain.exception.InvalidQuantityException;
import com.mecapro.mes.quality.domain.exception.NonConformityAlreadyDisposedException;
import com.mecapro.mes.quality.infrastructure.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

@Service
@Transactional
public class QualityService {

    private final QualityInspectionRepository inspectionRepository;
    private final QualityMeasurementRepository measurementRepository;
    private final QualityReleaseRepository releaseRepository;
    private final NonConformityRepository nonConformityRepository;
    private final ReworkCycleRepository reworkCycleRepository;
    private final ScrapRecordRepository scrapRecordRepository;
    private final HpRepository hpRepository;
    private final OperationRepository operationRepository;
    private final OperationExecutionRepository executionRepository;
    private final UserRepository userRepository;
    private final Clock clock;

    public QualityService(
            QualityInspectionRepository inspectionRepository,
            QualityMeasurementRepository measurementRepository,
            QualityReleaseRepository releaseRepository,
            NonConformityRepository nonConformityRepository,
            ReworkCycleRepository reworkCycleRepository,
            ScrapRecordRepository scrapRecordRepository,
            HpRepository hpRepository,
            OperationRepository operationRepository,
            OperationExecutionRepository executionRepository,
            UserRepository userRepository,
            Clock clock
    ) {
        this.inspectionRepository = Objects.requireNonNull(inspectionRepository, "inspectionRepository must not be null");
        this.measurementRepository = Objects.requireNonNull(measurementRepository, "measurementRepository must not be null");
        this.releaseRepository = Objects.requireNonNull(releaseRepository, "releaseRepository must not be null");
        this.nonConformityRepository = Objects.requireNonNull(nonConformityRepository, "nonConformityRepository must not be null");
        this.reworkCycleRepository = Objects.requireNonNull(reworkCycleRepository, "reworkCycleRepository must not be null");
        this.scrapRecordRepository = Objects.requireNonNull(scrapRecordRepository, "scrapRecordRepository must not be null");
        this.hpRepository = Objects.requireNonNull(hpRepository, "hpRepository must not be null");
        this.operationRepository = Objects.requireNonNull(operationRepository, "operationRepository must not be null");
        this.executionRepository = Objects.requireNonNull(executionRepository, "executionRepository must not be null");
        this.userRepository = Objects.requireNonNull(userRepository, "userRepository must not be null");
        this.clock = Objects.requireNonNull(clock, "clock must not be null");
    }

    public QualityInspection startInspection(StartInspectionCommand cmd) {
        Objects.requireNonNull(cmd, "command must not be null");
        UUID hpId = cmd.hpId();
        UUID actorUserId = cmd.actorUserId();

        Hp hp = hpRepository.findByIdForUpdate(hpId)
                .orElseThrow(() -> new QualityResourceNotFoundException("Hp not found: " + hpId));

        if (hp.getStatus() != HpStatus.PRODUCTION_COMPLETED) {
            throw new InvalidQualityLifecycleStateException(
                    "Hp must be in PRODUCTION_COMPLETED status to start inspection, but was: " + hp.getStatus()
            );
        }

        if (inspectionRepository.existsActiveByHpId(hpId)) {
            throw new ActiveInspectionConflictException("An active inspection already exists for HP " + hp.getCode());
        }

        User actor = userRepository.findById(actorUserId)
                .orElseThrow(() -> new QualityResourceNotFoundException("User not found: " + actorUserId));

        List<ReworkCycle> reworkCycles = reworkCycleRepository.findByHpIdOrderByCycleNumberAsc(hpId);
        ReworkCycle pendingReinspectionCycle = null;
        Operation reworkOp = null;

        for (ReworkCycle rc : reworkCycles) {
            Optional<Operation> opOpt = operationRepository.findByReworkCycleId(rc.getId());
            if (opOpt.isPresent() && opOpt.get().getStatus() == OperationStatus.COMPLETED) {
                if (!inspectionRepository.existsByReworkCycleId(rc.getId())) {
                    pendingReinspectionCycle = rc;
                    reworkOp = opOpt.get();
                    break;
                }
            }
        }

        InspectionType inspectionType;
        ReworkCycle targetReworkCycle;
        OperationExecution lastExecution;

        if (pendingReinspectionCycle != null) {
            final Operation finalReworkOp = reworkOp;
            inspectionType = InspectionType.REWORK_REINSPECTION;
            targetReworkCycle = pendingReinspectionCycle;
            lastExecution = executionRepository.findTopByOperationIdAndStatusOrderByCompletedAtDesc(finalReworkOp.getId(), OperationExecutionStatus.COMPLETED)
                    .orElseThrow(() -> new InvalidQualityLifecycleStateException("No completed execution found for rework operation: " + finalReworkOp.getCode()));
        } else {
            inspectionType = InspectionType.FINAL;
            targetReworkCycle = null;
            List<OperationExecution> completedExecs = executionRepository.findCompletedByHpIdOrderByCompletedAtDesc(hpId, OperationExecutionStatus.COMPLETED);
            if (completedExecs.isEmpty()) {
                throw new InvalidQualityLifecycleStateException("No completed execution found for HP: " + hp.getCode());
            }
            lastExecution = completedExecs.get(0);
        }

        Instant now = cmd.startedAt() != null ? cmd.startedAt() : Instant.now(clock);

        QualityInspection inspection = QualityInspection.start(
                UUID.randomUUID(), hp, lastExecution, targetReworkCycle, inspectionType, actor, now, cmd.observations()
        );

        try {
            return inspectionRepository.saveAndFlush(inspection);
        } catch (org.springframework.dao.DataIntegrityViolationException ex) {
            throw new ActiveInspectionConflictException("An active inspection already exists for HP " + hp.getCode());
        }
    }

    public QualityInspection completeInspection(CompleteInspectionCommand cmd) {
        Objects.requireNonNull(cmd, "command must not be null");
        UUID inspectionId = cmd.inspectionId();

        QualityInspection inspection = inspectionRepository.findByIdForUpdate(inspectionId)
                .orElseThrow(() -> new QualityResourceNotFoundException("Inspection not found: " + inspectionId));

        if (inspection.getStatus() != InspectionStatus.IN_PROGRESS) {
            throw new InvalidQualityLifecycleStateException(
                    "Inspection must be in IN_PROGRESS status to complete, but was: " + inspection.getStatus()
            );
        }

        OperationExecution lastExec = inspection.getLastExecution();
        if (lastExec == null || lastExec.getStatus() != OperationExecutionStatus.COMPLETED) {
            throw new InvalidQualityLifecycleStateException("Last execution is not completed for inspection: " + inspection.getId());
        }

        if (cmd.inspectedQty() == null || cmd.inspectedQty().compareTo(lastExec.getProcessedQty()) != 0) {
            throw new InvalidQuantityException(
                    "Inspected quantity (" + cmd.inspectedQty() + ") must match last execution processed quantity (" + lastExec.getProcessedQty() + ")"
            );
        }

        Instant now = cmd.completedAt() != null ? cmd.completedAt() : Instant.now(clock);

        if (cmd.measurements() != null && !cmd.measurements().isEmpty()) {
            for (MeasurementItemInput item : cmd.measurements()) {
                if (item.measurementType() == MeasurementType.NUMERIC) {
                    QualityMeasurement m = QualityMeasurement.createNumeric(
                            UUID.randomUUID(),
                            inspection,
                            item.characteristic(),
                            item.nominalValue(),
                            item.toleranceMin(),
                            item.toleranceMax(),
                            item.measuredValue(),
                            item.conforming(),
                            item.notes(),
                            now
                    );
                    measurementRepository.save(m);
                } else {
                    QualityMeasurement m = QualityMeasurement.createAttribute(
                            UUID.randomUUID(),
                            inspection,
                            item.characteristic(),
                            item.observedValue(),
                            item.conforming(),
                            item.notes(),
                            now
                    );
                    measurementRepository.save(m);
                }
            }
        }

        inspection.complete(cmd.inspectedQty(), cmd.conformingQty(), cmd.nonconformingQty(), cmd.observations(), now);
        return inspectionRepository.saveAndFlush(inspection);
    }

    public QualityRelease releaseInspection(ReleaseInspectionCommand cmd) {
        Objects.requireNonNull(cmd, "command must not be null");
        UUID inspectionId = cmd.inspectionId();

        QualityInspection inspection = inspectionRepository.findByIdForUpdate(inspectionId)
                .orElseThrow(() -> new QualityResourceNotFoundException("Inspection not found: " + inspectionId));

        if (inspection.getStatus() != InspectionStatus.COMPLETED) {
            throw new InvalidQualityLifecycleStateException(
                    "Inspection must be COMPLETED to issue release, but was: " + inspection.getStatus()
            );
        }

        if (inspection.getConformingQty() == null || inspection.getConformingQty().compareTo(BigDecimal.ZERO) <= 0) {
            throw new InvalidQualityLifecycleStateException(
                    "Cannot release inspection without conforming quantity (conformingQty = " + inspection.getConformingQty() + ")"
            );
        }

        if (releaseRepository.existsByInspectionId(inspectionId)) {
            throw new QualityReleaseAlreadyExistsException("A release already exists for inspection: " + inspectionId);
        }

        User actor = userRepository.findById(cmd.actorUserId())
                .orElseThrow(() -> new QualityResourceNotFoundException("User not found: " + cmd.actorUserId()));

        Instant now = cmd.releasedAt() != null ? cmd.releasedAt() : Instant.now(clock);

        QualityRelease release = QualityRelease.create(
                UUID.randomUUID(), inspection, inspection.getHp(), inspection.getConformingQty(), actor, now, cmd.notes()
        );

        try {
            return releaseRepository.saveAndFlush(release);
        } catch (org.springframework.dao.DataIntegrityViolationException ex) {
            throw new QualityReleaseAlreadyExistsException("A release already exists for inspection: " + inspectionId);
        }
    }

    public NonConformity createNonConformity(CreateNonConformityCommand cmd) {
        Objects.requireNonNull(cmd, "command must not be null");
        UUID inspectionId = cmd.inspectionId();

        QualityInspection inspection = inspectionRepository.findByIdForUpdate(inspectionId)
                .orElseThrow(() -> new QualityResourceNotFoundException("Inspection not found: " + inspectionId));

        if (inspection.getStatus() != InspectionStatus.COMPLETED) {
            throw new InvalidQualityLifecycleStateException(
                    "Inspection must be COMPLETED to create non-conformity, but was: " + inspection.getStatus()
            );
        }

        if (inspection.getNonconformingQty() == null || inspection.getNonconformingQty().compareTo(BigDecimal.ZERO) <= 0) {
            throw new InvalidQualityLifecycleStateException("Cannot create non-conformity for inspection without nonconforming quantity");
        }

        if (cmd.affectedQty() == null || cmd.affectedQty().compareTo(BigDecimal.ZERO) <= 0) {
            throw new InvalidQuantityException("Affected quantity must be greater than zero");
        }

        BigDecimal existingAffected = nonConformityRepository.sumAffectedQtyByInspectionId(inspectionId);
        if (existingAffected == null) {
            existingAffected = BigDecimal.ZERO;
        }
        BigDecimal newTotal = existingAffected.add(cmd.affectedQty());
        if (newTotal.compareTo(inspection.getNonconformingQty()) > 0) {
            throw new NonConformityCoverageExceededException(
                    "Total affected quantity (" + newTotal + ") would exceed inspection nonconforming quantity (" + inspection.getNonconformingQty() + ")"
            );
        }

        User actor = userRepository.findById(cmd.actorUserId())
                .orElseThrow(() -> new QualityResourceNotFoundException("User not found: " + cmd.actorUserId()));

        Instant now = cmd.createdAt() != null ? cmd.createdAt() : Instant.now(clock);

        NonConformity nc = NonConformity.create(
                UUID.randomUUID(), inspection, inspection.getHp(), cmd.affectedQty(), cmd.defectCode(), cmd.description(), actor, now
        );

        return nonConformityRepository.saveAndFlush(nc);
    }

    public ReworkCycle disposeNonConformityAsRework(DisposeReworkCommand cmd) {
        Objects.requireNonNull(cmd, "command must not be null");
        UUID nonConformityId = cmd.nonConformityId();

        // 1. Locator pre-lock (proyección escalar) para no cachear entidad desactualizada
        UUID hpId = nonConformityRepository.findHpIdById(nonConformityId)
                .orElseThrow(() -> new QualityResourceNotFoundException("NonConformity not found: " + nonConformityId));

        // 2. Canonical lock ordering: Hp -> NonConformity
        Hp hp = hpRepository.findByIdForUpdate(hpId)
                .orElseThrow(() -> new QualityResourceNotFoundException("Hp not found: " + hpId));

        NonConformity nc = nonConformityRepository.findByIdForUpdate(nonConformityId)
                .orElseThrow(() -> new QualityResourceNotFoundException("NonConformity not found: " + nonConformityId));

        if (nc.getDisposition() != NonConformityDisposition.PENDING) {
            throw new NonConformityAlreadyDisposedException("NonConformity " + nonConformityId + " is already disposed: " + nc.getDisposition());
        }

        if (cmd.reworkDescription() == null || cmd.reworkDescription().trim().isEmpty()) {
            throw new IllegalArgumentException("Rework description must not be blank");
        }

        User actor = userRepository.findById(cmd.actorUserId())
                .orElseThrow(() -> new QualityResourceNotFoundException("User not found: " + cmd.actorUserId()));

        Instant now = cmd.disposedAt() != null ? cmd.disposedAt() : Instant.now(clock);

        nc.disposeRework(actor, now);
        nonConformityRepository.save(nc);

        int cycleNumber = reworkCycleRepository.findByHpIdOrderByCycleNumberAsc(hp.getId()).size() + 1;

        ReworkCycle rc = ReworkCycle.create(
                UUID.randomUUID(), nc, hp, nc.getAffectedQty(), cycleNumber, actor, now
        );
        reworkCycleRepository.save(rc);

        List<Operation> existingOps = operationRepository.findByHpIdOrderBySequenceNoAsc(hp.getId());
        int maxSeq = existingOps.stream().mapToInt(Operation::getSequenceNo).max().orElse(0);
        int nextSeq = maxSeq + 10;

        Operation reworkOp = new Operation(
                UUID.randomUUID(),
                hp,
                nextSeq,
                "OP-R" + nextSeq,
                "REWORK",
                cmd.reworkDescription().trim(),
                cmd.estimatedMinutes(),
                OperationStatus.READY,
                actor,
                now,
                now,
                rc
        );
        operationRepository.save(reworkOp);

        hp.setStatus(HpStatus.IN_PRODUCTION);
        hp.setUpdatedAt(now);
        hpRepository.saveAndFlush(hp);

        return rc;
    }

    public ScrapRecord disposeNonConformityAsScrap(DisposeScrapCommand cmd) {
        Objects.requireNonNull(cmd, "command must not be null");
        UUID nonConformityId = cmd.nonConformityId();

        // 1. Locator pre-lock (proyección escalar) para no cachear entidad desactualizada
        UUID hpId = nonConformityRepository.findHpIdById(nonConformityId)
                .orElseThrow(() -> new QualityResourceNotFoundException("NonConformity not found: " + nonConformityId));

        // 2. Canonical lock ordering: Hp -> NonConformity
        Hp hp = hpRepository.findByIdForUpdate(hpId)
                .orElseThrow(() -> new QualityResourceNotFoundException("Hp not found: " + hpId));

        NonConformity nc = nonConformityRepository.findByIdForUpdate(nonConformityId)
                .orElseThrow(() -> new QualityResourceNotFoundException("NonConformity not found: " + nonConformityId));

        if (nc.getDisposition() != NonConformityDisposition.PENDING) {
            throw new NonConformityAlreadyDisposedException("NonConformity " + nonConformityId + " is already disposed: " + nc.getDisposition());
        }

        if (cmd.reasonCode() == null || cmd.reasonCode().trim().isEmpty()) {
            throw new IllegalArgumentException("Reason code must not be blank");
        }

        User actor = userRepository.findById(cmd.actorUserId())
                .orElseThrow(() -> new QualityResourceNotFoundException("User not found: " + cmd.actorUserId()));

        Instant now = cmd.disposedAt() != null ? cmd.disposedAt() : Instant.now(clock);

        nc.disposeScrap(actor, now);
        nonConformityRepository.save(nc);

        ScrapRecord scrapRecord = ScrapRecord.create(
                UUID.randomUUID(), nc, hp, nc.getAffectedQty(), cmd.reasonCode().trim(), cmd.notes(), actor, now
        );

        return scrapRecordRepository.saveAndFlush(scrapRecord);
    }
}
