package com.mecapro.mes.quality.application;

import com.mecapro.mes.production.domain.Hp;
import com.mecapro.mes.production.domain.HpStatus;
import com.mecapro.mes.production.domain.Operation;
import com.mecapro.mes.production.domain.OperationStatus;
import com.mecapro.mes.production.infrastructure.HpRepository;
import com.mecapro.mes.production.infrastructure.OperationRepository;
import com.mecapro.mes.quality.application.dto.*;
import com.mecapro.mes.quality.application.exception.QualityResourceNotFoundException;
import com.mecapro.mes.quality.domain.*;
import com.mecapro.mes.quality.infrastructure.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.*;

@Service
@Transactional(readOnly = true)
public class QualityQueryService {

    private final HpRepository hpRepository;
    private final QualityInspectionRepository inspectionRepository;
    private final QualityMeasurementRepository measurementRepository;
    private final QualityReleaseRepository releaseRepository;
    private final NonConformityRepository nonConformityRepository;
    private final ReworkCycleRepository reworkCycleRepository;
    private final ScrapRecordRepository scrapRecordRepository;
    private final OperationRepository operationRepository;

    public QualityQueryService(
            HpRepository hpRepository,
            QualityInspectionRepository inspectionRepository,
            QualityMeasurementRepository measurementRepository,
            QualityReleaseRepository releaseRepository,
            NonConformityRepository nonConformityRepository,
            ReworkCycleRepository reworkCycleRepository,
            ScrapRecordRepository scrapRecordRepository,
            OperationRepository operationRepository
    ) {
        this.hpRepository = hpRepository;
        this.inspectionRepository = inspectionRepository;
        this.measurementRepository = measurementRepository;
        this.releaseRepository = releaseRepository;
        this.nonConformityRepository = nonConformityRepository;
        this.reworkCycleRepository = reworkCycleRepository;
        this.scrapRecordRepository = scrapRecordRepository;
        this.operationRepository = operationRepository;
    }

    public List<QualityQueueItem> getQualityQueue(UUID plantId) {
        List<Hp> hps = hpRepository.findProductionCompletedByPlantId(plantId);
        List<QualityQueueItem> queue = new ArrayList<>();

        for (Hp hp : hps) {
            HpQualitySummary summary = getHpQualitySummary(hp.getId());
            if (summary.qualityState() == HpQualityState.RELEASED
                    || summary.qualityState() == HpQualityState.SCRAPPED
                    || summary.qualityState() == HpQualityState.CLOSED_WITH_SCRAP) {
                continue;
            }

            InspectionType pendingInspectionType = summary.qualityState() == HpQualityState.WAITING_REINSPECTION
                    ? InspectionType.REWORK_REINSPECTION
                    : InspectionType.FINAL;

            queue.add(new QualityQueueItem(
                    hp.getId(),
                    hp.getCode(),
                    hp.getWorkOrder().getId(),
                    hp.getWorkOrder().getCode(),
                    hp.getWorkOrder().getPlant().getId(),
                    hp.getWorkOrder().getPlant().getName(),
                    hp.getPlannedQty(),
                    pendingInspectionType,
                    summary.qualityState(),
                    summary.activeInspectionId(),
                    hp.getUpdatedAt()
            ));
        }

        return queue;
    }

    public QualityInspectionDetail getInspectionDetail(UUID id) {
        QualityInspection inspection = inspectionRepository.findByIdWithDetails(id)
                .orElseThrow(() -> new QualityResourceNotFoundException("QualityInspection not found: " + id));

        List<QualityMeasurementDetail> measurements = measurementRepository.findByInspectionIdOrderByCreatedAtAsc(id)
                .stream()
                .map(QualityMeasurementDetail::from)
                .toList();

        QualityReleaseDetail release = releaseRepository.findByInspectionId(id)
                .map(QualityReleaseDetail::from)
                .orElse(null);

        List<NonConformityDetail> nonConformities = nonConformityRepository.findByInspectionIdOrderByCreatedAtAsc(id)
                .stream()
                .map(this::toNcDetail)
                .toList();

        return QualityInspectionDetail.from(inspection, measurements, release, nonConformities);
    }

    public Optional<QualityInspectionDetail> getActiveInspection(UUID hpId) {
        return inspectionRepository.findActiveByHpId(hpId).map(i -> getInspectionDetail(i.getId()));
    }

    public List<QualityInspectionHistoryItem> getInspectionHistory(UUID hpId) {
        return inspectionRepository.findByHpIdOrderByStartedAtAsc(hpId).stream()
                .map(i -> QualityInspectionHistoryItem.from(i, releaseRepository.existsByInspectionId(i.getId())))
                .toList();
    }

    public List<NonConformityDetail> getNonConformities(UUID inspectionId) {
        return nonConformityRepository.findByInspectionIdOrderByCreatedAtAsc(inspectionId).stream()
                .map(this::toNcDetail)
                .toList();
    }

    public NonConformityDetail getNonConformityDetail(UUID id) {
        return nonConformityRepository.findByIdWithDetails(id)
                .map(this::toNcDetail)
                .orElseThrow(() -> new QualityResourceNotFoundException("NonConformity not found: " + id));
    }

    public HpQualitySummary getHpQualitySummary(UUID hpId) {
        Hp hp = hpRepository.findById(hpId)
                .orElseThrow(() -> new QualityResourceNotFoundException("Hp not found: " + hpId));

        List<QualityInspection> inspections = inspectionRepository.findByHpIdOrderByStartedAtAsc(hpId);
        Optional<QualityInspection> activeInspection = inspections.stream()
                .filter(i -> i.getStatus() == InspectionStatus.IN_PROGRESS)
                .findFirst();

        BigDecimal totalReleasedQty = releaseRepository.sumReleasedQtyByHpId(hpId);
        if (totalReleasedQty == null) {
            totalReleasedQty = BigDecimal.ZERO;
        }
        BigDecimal totalScrapQty = scrapRecordRepository.sumScrapQtyByHpId(hpId);
        if (totalScrapQty == null) {
            totalScrapQty = BigDecimal.ZERO;
        }

        List<ReworkCycle> reworkCycles = reworkCycleRepository.findByHpIdOrderByCycleNumberAsc(hpId);
        UUID activeReworkCycleId = null;
        OperationStatus activeReworkOperationStatus = null;
        ReworkCycle waitingReinspectionReworkCycle = null;

        for (ReworkCycle rc : reworkCycles) {
            Optional<Operation> opOpt = operationRepository.findByReworkCycleId(rc.getId());
            if (opOpt.isPresent()) {
                Operation op = opOpt.get();
                if (op.getStatus() == OperationStatus.READY || op.getStatus() == OperationStatus.SCHEDULED || op.getStatus() == OperationStatus.IN_PROGRESS) {
                    activeReworkCycleId = rc.getId();
                    activeReworkOperationStatus = op.getStatus();
                } else if (op.getStatus() == OperationStatus.COMPLETED) {
                    boolean reinspected = inspectionRepository.existsByReworkCycleId(rc.getId());
                    if (!reinspected) {
                        waitingReinspectionReworkCycle = rc;
                    }
                }
            }
        }

        BigDecimal pendingNonConformityQty = BigDecimal.ZERO;
        BigDecimal pendingDispositionQty = BigDecimal.ZERO;

        for (QualityInspection insp : inspections) {
            if (insp.getStatus() == InspectionStatus.COMPLETED && insp.getNonconformingQty() != null && insp.getNonconformingQty().compareTo(BigDecimal.ZERO) > 0) {
                BigDecimal registeredNcQty = nonConformityRepository.sumAffectedQtyByInspectionId(insp.getId());
                if (registeredNcQty == null) {
                    registeredNcQty = BigDecimal.ZERO;
                }
                BigDecimal unallocated = insp.getNonconformingQty().subtract(registeredNcQty);
                if (unallocated.compareTo(BigDecimal.ZERO) > 0) {
                    pendingNonConformityQty = pendingNonConformityQty.add(unallocated);
                }
            }
        }

        List<NonConformity> allNcs = nonConformityRepository.findByHpIdOrderByCreatedAtAsc(hpId);
        for (NonConformity nc : allNcs) {
            if (nc.getDisposition() == NonConformityDisposition.PENDING) {
                pendingDispositionQty = pendingDispositionQty.add(nc.getAffectedQty());
            }
        }

        boolean hasPendingRelease = inspections.stream()
                .filter(i -> i.getStatus() == InspectionStatus.COMPLETED && i.getConformingQty() != null && i.getConformingQty().compareTo(BigDecimal.ZERO) > 0)
                .anyMatch(i -> !releaseRepository.existsByInspectionId(i.getId()));

        HpQualityState qualityState;

        if (activeInspection.isPresent()) {
            qualityState = HpQualityState.IN_INSPECTION;
        } else if (activeReworkCycleId != null) {
            qualityState = HpQualityState.IN_REWORK;
        } else if (waitingReinspectionReworkCycle != null) {
            qualityState = HpQualityState.WAITING_REINSPECTION;
        } else if (pendingNonConformityQty.compareTo(BigDecimal.ZERO) > 0 || pendingDispositionQty.compareTo(BigDecimal.ZERO) > 0) {
            qualityState = HpQualityState.NON_CONFORMING_PENDING_DISPOSITION;
        } else if (hasPendingRelease) {
            qualityState = HpQualityState.CONFORMING_PENDING_RELEASE;
        } else if (totalReleasedQty.add(totalScrapQty).compareTo(hp.getPlannedQty()) == 0) {
            if (totalReleasedQty.compareTo(hp.getPlannedQty()) == 0) {
                qualityState = HpQualityState.RELEASED;
            } else if (totalScrapQty.compareTo(hp.getPlannedQty()) == 0) {
                qualityState = HpQualityState.SCRAPPED;
            } else {
                qualityState = HpQualityState.CLOSED_WITH_SCRAP;
            }
        } else if (totalReleasedQty.compareTo(BigDecimal.ZERO) > 0) {
            qualityState = HpQualityState.PARTIALLY_RELEASED;
        } else if (hp.getStatus() == HpStatus.PRODUCTION_COMPLETED && inspections.isEmpty()) {
            qualityState = HpQualityState.WAITING_INSPECTION;
        } else {
            qualityState = HpQualityState.WAITING_INSPECTION;
        }

        BigDecimal pendingInspectionQty;
        if (activeInspection.isPresent()) {
            pendingInspectionQty = activeInspection.get().getLastExecution().getProcessedQty();
        } else if (qualityState == HpQualityState.WAITING_INSPECTION) {
            pendingInspectionQty = hp.getPlannedQty();
        } else if (qualityState == HpQualityState.WAITING_REINSPECTION && waitingReinspectionReworkCycle != null) {
            pendingInspectionQty = waitingReinspectionReworkCycle.getReworkQty();
        } else {
            pendingInspectionQty = BigDecimal.ZERO;
        }

        return new HpQualitySummary(
                hp.getId(),
                hp.getCode(),
                hp.getPlannedQty(),
                qualityState,
                totalReleasedQty,
                totalScrapQty,
                pendingInspectionQty,
                activeInspection.map(QualityInspection::getId).orElse(null),
                inspections.size(),
                pendingNonConformityQty,
                pendingDispositionQty,
                activeReworkCycleId,
                activeReworkOperationStatus,
                reworkCycles.size()
        );
    }

    private NonConformityDetail toNcDetail(NonConformity nc) {
        ReworkCycleDetail rcDetail = reworkCycleRepository.findByNonConformityId(nc.getId())
                .map(ReworkCycleDetail::from)
                .orElse(null);

        ScrapRecordDetail scrapDetail = scrapRecordRepository.findByNonConformityId(nc.getId())
                .map(ScrapRecordDetail::from)
                .orElse(null);

        return NonConformityDetail.from(nc, rcDetail, scrapDetail);
    }
}
