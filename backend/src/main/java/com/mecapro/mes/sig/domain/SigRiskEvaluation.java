package com.mecapro.mes.sig.domain;

import com.mecapro.mes.sig.domain.exception.InvalidRiskEvaluationException;

public record SigRiskEvaluation(
        int probability,
        int severity,
        int riskScore,
        SigRiskLevel riskLevel,
        boolean acceptable
) {

    public static SigRiskEvaluation evaluate(int probability, int severity) {
        if (probability < 1 || probability > 5) {
            throw new InvalidRiskEvaluationException("Probability must be between 1 and 5. Given: " + probability);
        }
        if (severity < 1 || severity > 5) {
            throw new InvalidRiskEvaluationException("Severity must be between 1 and 5. Given: " + severity);
        }

        int score = probability * severity;
        SigRiskLevel level;
        boolean acceptable;

        if (score <= 4) {
            level = SigRiskLevel.LOW;
            acceptable = true;
        } else if (score <= 9) {
            level = SigRiskLevel.MEDIUM;
            acceptable = true;
        } else if (score <= 16) {
            level = SigRiskLevel.HIGH;
            acceptable = false;
        } else {
            level = SigRiskLevel.CRITICAL;
            acceptable = false;
        }

        return new SigRiskEvaluation(probability, severity, score, level, acceptable);
    }
}
