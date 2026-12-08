package com.mecapro.mes.sig.domain;

import com.mecapro.mes.sig.domain.exception.InvalidRiskEvaluationException;

import java.util.Objects;
import java.util.UUID;

/**
 * Pure domain entity representing an individual risk row within a {@link SigRiskAssessment} matrix (IPERC).
 * Invariants:
 * - Does NOT maintain independent lifecycle status (status belongs to SigRiskAssessment).
 * - Probability and severity must be within [1..5], validated via {@link SigRiskEvaluation}.
 * - riskScore and riskLevel are strictly derived and immutable from outside the entity.
 */
public class SigRiskAssessmentItem {

    private final UUID id;
    private final UUID assessmentId;
    private int sequenceNo;
    private String processName;
    private String activity;
    private boolean routine;
    private String hazard;
    private String risk;
    private String existingControls;
    private String proposedControls;
    private int probability;
    private int severity;
    private int riskScore;
    private SigRiskLevel riskLevel;
    private UUID responsibleUserId;

    public SigRiskAssessmentItem(
            UUID id,
            UUID assessmentId,
            int sequenceNo,
            String processName,
            String activity,
            boolean routine,
            String hazard,
            String risk,
            String existingControls,
            String proposedControls,
            int probability,
            int severity,
            UUID responsibleUserId
    ) {
        this.id = Objects.requireNonNull(id, "id must not be null");
        this.assessmentId = Objects.requireNonNull(assessmentId, "assessmentId must not be null");
        setSequenceNo(sequenceNo);
        setProcessName(processName);
        setActivity(activity);
        this.routine = routine;
        setHazard(hazard);
        setRisk(risk);
        setExistingControls(existingControls);
        this.proposedControls = proposedControls;
        updateEvaluation(probability, severity);
        this.responsibleUserId = responsibleUserId;
    }

    public static SigRiskAssessmentItem create(
            UUID id,
            UUID assessmentId,
            int sequenceNo,
            String processName,
            String activity,
            boolean routine,
            String hazard,
            String risk,
            String existingControls,
            String proposedControls,
            int probability,
            int severity,
            UUID responsibleUserId
    ) {
        return new SigRiskAssessmentItem(
                id, assessmentId, sequenceNo, processName, activity, routine,
                hazard, risk, existingControls, proposedControls, probability, severity, responsibleUserId
        );
    }

    public void updateEvaluation(int probability, int severity) {
        SigRiskEvaluation evaluation = SigRiskEvaluation.evaluate(probability, severity);
        this.probability = evaluation.probability();
        this.severity = evaluation.severity();
        this.riskScore = evaluation.riskScore();
        this.riskLevel = evaluation.riskLevel();
    }

    public UUID getId() {
        return id;
    }

    public UUID getAssessmentId() {
        return assessmentId;
    }

    public int getSequenceNo() {
        return sequenceNo;
    }

    public void setSequenceNo(int sequenceNo) {
        if (sequenceNo <= 0) {
            throw new IllegalArgumentException("sequenceNo must be greater than zero");
        }
        this.sequenceNo = sequenceNo;
    }

    public String getProcessName() {
        return processName;
    }

    public void setProcessName(String processName) {
        if (processName == null || processName.trim().isEmpty()) {
            throw new IllegalArgumentException("processName must not be blank");
        }
        this.processName = processName.trim();
    }

    public String getActivity() {
        return activity;
    }

    public void setActivity(String activity) {
        if (activity == null || activity.trim().isEmpty()) {
            throw new IllegalArgumentException("activity must not be blank");
        }
        this.activity = activity.trim();
    }

    public boolean isRoutine() {
        return routine;
    }

    public void setRoutine(boolean routine) {
        this.routine = routine;
    }

    public String getHazard() {
        return hazard;
    }

    public void setHazard(String hazard) {
        if (hazard == null || hazard.trim().isEmpty()) {
            throw new IllegalArgumentException("hazard must not be blank");
        }
        this.hazard = hazard.trim();
    }

    public String getRisk() {
        return risk;
    }

    public void setRisk(String risk) {
        if (risk == null || risk.trim().isEmpty()) {
            throw new IllegalArgumentException("risk must not be blank");
        }
        this.risk = risk.trim();
    }

    public String getExistingControls() {
        return existingControls;
    }

    public void setExistingControls(String existingControls) {
        if (existingControls == null || existingControls.trim().isEmpty()) {
            throw new IllegalArgumentException("existingControls must not be blank");
        }
        this.existingControls = existingControls.trim();
    }

    public String getProposedControls() {
        return proposedControls;
    }

    public void setProposedControls(String proposedControls) {
        this.proposedControls = proposedControls;
    }

    public int getProbability() {
        return probability;
    }

    public int getSeverity() {
        return severity;
    }

    public int getRiskScore() {
        return riskScore;
    }

    public SigRiskLevel getRiskLevel() {
        return riskLevel;
    }

    public UUID getResponsibleUserId() {
        return responsibleUserId;
    }

    public void setResponsibleUserId(UUID responsibleUserId) {
        this.responsibleUserId = responsibleUserId;
    }
}
