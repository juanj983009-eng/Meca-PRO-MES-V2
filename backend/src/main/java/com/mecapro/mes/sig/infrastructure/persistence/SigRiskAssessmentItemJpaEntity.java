package com.mecapro.mes.sig.infrastructure.persistence;

import com.mecapro.mes.sig.domain.SigRiskLevel;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "sig_risk_assessment_items", schema = "app")
public class SigRiskAssessmentItemJpaEntity {

    @Id
    @Column(name = "id", nullable = false)
    private UUID id;

    @Column(name = "assessment_id", nullable = false)
    private UUID assessmentId;

    @Column(name = "sequence_no", nullable = false)
    private int sequenceNo;

    @Column(name = "process_name", length = 150, nullable = false)
    private String processName;

    @Column(name = "activity", length = 150, nullable = false)
    private String activity;

    @Column(name = "routine", nullable = false)
    private boolean routine;

    @Column(name = "hazard", length = 255, nullable = false)
    private String hazard;

    @Column(name = "risk", length = 255, nullable = false)
    private String risk;

    @Column(name = "existing_controls", nullable = false, columnDefinition = "TEXT")
    private String existingControls;

    @Column(name = "proposed_controls", columnDefinition = "TEXT")
    private String proposedControls;

    @Column(name = "probability", nullable = false)
    private int probability;

    @Column(name = "severity", nullable = false)
    private int severity;

    @Column(name = "risk_score", nullable = false)
    private int riskScore;

    @Enumerated(EnumType.STRING)
    @Column(name = "risk_level", length = 20, nullable = false)
    private SigRiskLevel riskLevel;

    @Column(name = "responsible_user_id")
    private UUID responsibleUserId;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @Version
    @Column(name = "version", nullable = false)
    private Long version;

    protected SigRiskAssessmentItemJpaEntity() {
    }

    public SigRiskAssessmentItemJpaEntity(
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
            int riskScore,
            SigRiskLevel riskLevel,
            UUID responsibleUserId,
            Instant createdAt,
            Instant updatedAt,
            Long version
    ) {
        this.id = id;
        this.assessmentId = assessmentId;
        this.sequenceNo = sequenceNo;
        this.processName = processName;
        this.activity = activity;
        this.routine = routine;
        this.hazard = hazard;
        this.risk = risk;
        this.existingControls = existingControls;
        this.proposedControls = proposedControls;
        this.probability = probability;
        this.severity = severity;
        this.riskScore = riskScore;
        this.riskLevel = riskLevel;
        this.responsibleUserId = responsibleUserId;
        this.createdAt = createdAt;
        this.updatedAt = updatedAt;
        this.version = version;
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

    public String getProcessName() {
        return processName;
    }

    public String getActivity() {
        return activity;
    }

    public boolean isRoutine() {
        return routine;
    }

    public String getHazard() {
        return hazard;
    }

    public String getRisk() {
        return risk;
    }

    public String getExistingControls() {
        return existingControls;
    }

    public String getProposedControls() {
        return proposedControls;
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

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }

    public Long getVersion() {
        return version;
    }

    public void setSequenceNo(int sequenceNo) {
        this.sequenceNo = sequenceNo;
    }

    public void setProcessName(String processName) {
        this.processName = processName;
    }

    public void setActivity(String activity) {
        this.activity = activity;
    }

    public void setRoutine(boolean routine) {
        this.routine = routine;
    }

    public void setHazard(String hazard) {
        this.hazard = hazard;
    }

    public void setRisk(String risk) {
        this.risk = risk;
    }

    public void setExistingControls(String existingControls) {
        this.existingControls = existingControls;
    }

    public void setProposedControls(String proposedControls) {
        this.proposedControls = proposedControls;
    }

    public void setProbability(int probability) {
        this.probability = probability;
    }

    public void setSeverity(int severity) {
        this.severity = severity;
    }

    public void setRiskScore(int riskScore) {
        this.riskScore = riskScore;
    }

    public void setRiskLevel(SigRiskLevel riskLevel) {
        this.riskLevel = riskLevel;
    }

    public void setResponsibleUserId(UUID responsibleUserId) {
        this.responsibleUserId = responsibleUserId;
    }

    public void setUpdatedAt(Instant updatedAt) {
        this.updatedAt = updatedAt;
    }
}
