package com.mecapro.mes.sig.domain;

import com.mecapro.mes.sig.domain.exception.InvalidRiskEvaluationException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DisplayName("SigRiskEvaluation Value Object & Calculator Unit Tests")
class SigRiskEvaluationTest {

    @Nested
    @DisplayName("1. Input Range Validation")
    class ValidationTests {

        @ParameterizedTest
        @ValueSource(ints = {-1, 0, 6, 10})
        @DisplayName("1.1 Probability fuera del rango 1..5 lanza InvalidRiskEvaluationException")
        void invalidProbabilityThrowsException(int invalidProb) {
            assertThatThrownBy(() -> SigRiskEvaluation.evaluate(invalidProb, 3))
                    .isInstanceOf(InvalidRiskEvaluationException.class)
                    .hasMessageContaining("Probability must be between 1 and 5");
        }

        @ParameterizedTest
        @ValueSource(ints = {-2, 0, 6, 99})
        @DisplayName("1.2 Severity fuera del rango 1..5 lanza InvalidRiskEvaluationException")
        void invalidSeverityThrowsException(int invalidSev) {
            assertThatThrownBy(() -> SigRiskEvaluation.evaluate(3, invalidSev))
                    .isInstanceOf(InvalidRiskEvaluationException.class)
                    .hasMessageContaining("Severity must be between 1 and 5");
        }
    }

    @Nested
    @DisplayName("2. Risk Score & Band Calculation")
    class CalculationTests {

        @ParameterizedTest(name = "P={0}, S={1} -> Score={2}, Level={3}, Acceptable={4}")
        @CsvSource({
                "1, 1, 1, LOW, true",
                "1, 4, 4, LOW, true",
                "2, 2, 4, LOW, true",
                "1, 5, 5, MEDIUM, true",
                "3, 3, 9, MEDIUM, true",
                "2, 4, 8, MEDIUM, true",
                "2, 5, 10, HIGH, false",
                "4, 4, 16, HIGH, false",
                "3, 5, 15, HIGH, false",
                "4, 5, 20, CRITICAL, false",
                "5, 5, 25, CRITICAL, false"
        })
        @DisplayName("2.1 Límites y umbrales exactos de scoring 5x5 según ADR-012")
        void boundaryScoringAndBands(int prob, int sev, int expectedScore, SigRiskLevel expectedLevel, boolean expectedAcceptable) {
            SigRiskEvaluation evaluation = SigRiskEvaluation.evaluate(prob, sev);

            assertThat(evaluation.probability()).isEqualTo(prob);
            assertThat(evaluation.severity()).isEqualTo(sev);
            assertThat(evaluation.riskScore()).isEqualTo(expectedScore);
            assertThat(evaluation.riskLevel()).isEqualTo(expectedLevel);
            assertThat(evaluation.acceptable()).isEqualTo(expectedAcceptable);
        }
    }

    @Nested
    @DisplayName("3. Acceptability Rules")
    class AcceptabilityTests {

        @Test
        @DisplayName("3.1 LOW y MEDIUM son aceptables operacionalmente")
        void lowAndMediumAreAcceptable() {
            assertThat(SigRiskEvaluation.evaluate(1, 1).acceptable()).isTrue();
            assertThat(SigRiskEvaluation.evaluate(2, 2).acceptable()).isTrue();
            assertThat(SigRiskEvaluation.evaluate(3, 3).acceptable()).isTrue();
        }

        @Test
        @DisplayName("3.2 HIGH y CRITICAL no son aceptables operacionalmente")
        void highAndCriticalAreNotAcceptable() {
            assertThat(SigRiskEvaluation.evaluate(2, 5).acceptable()).isFalse();
            assertThat(SigRiskEvaluation.evaluate(4, 4).acceptable()).isFalse();
            assertThat(SigRiskEvaluation.evaluate(5, 5).acceptable()).isFalse();
        }
    }
}
