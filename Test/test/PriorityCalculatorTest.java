import java.util.Set;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.junit.jupiter.api.Assertions.assertEquals;

class PriorityCalculatorTest {
    private final PriorityCalculator priorities = new StandardPriorityCalculator();

    @ParameterizedTest
    @CsvSource({"INJURED,5", "TRAPPED,4", "ABANDONED,2", "DISPLACED,1"})
    void usesTheConditionWeight(Incident.Condition condition, int points) {
        assertEquals(points, priorities.score(incident(condition, 1, false, Incident.Risk.LOW)));
    }

    @ParameterizedTest
    @CsvSource({"0,Low", "4,Low", "5,Medium", "7,Medium", "8,High", "10,High", "11,Critical"})
    void classifiesScoresAtTheBoundaries(int score, String label) {
        assertEquals(label, priorities.label(score));
    }

    @Test
    void addsDangerAndEnvironmentalRiskAndCapsTheCountContribution() {
        assertEquals(6, priorities.score(incident(Incident.Condition.TRAPPED, 1, false, Incident.Risk.MEDIUM)));
        assertEquals(14, priorities.score(incident(Incident.Condition.INJURED, 1, true, Incident.Risk.HIGH)));
        assertEquals(17, priorities.score(incident(Incident.Condition.INJURED, 20, true, Incident.Risk.HIGH)));
    }

    private Incident incident(Incident.Condition condition, int count, boolean danger, Incident.Risk risk) {
        return new Incident(1, Incident.AnimalType.BIRD, condition, "North", count, danger, risk,
                Set.of(), Set.of(), "demo@example.org", Incident.Status.PENDING_ASSIGNMENT, "");
    }
}
