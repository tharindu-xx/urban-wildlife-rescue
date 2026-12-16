abstract class PriorityCalculator {
    final int score(Incident incident) {
        int dangerPoints = incident.immediateDanger() ? 5 : 0;
        int countPoints = Math.min(incident.animalCount() - 1, 3);
        int riskPoints = switch (incident.risk()) {
            case LOW -> 0;
            case MEDIUM -> 2;
            case HIGH -> 4;
        };
        return conditionPoints(incident.condition()) + dangerPoints + countPoints + riskPoints;
    }

    protected abstract int conditionPoints(Incident.Condition condition);

    final String label(int score) {
        if (score >= 11) {
            return "Critical";
        }
        if (score >= 8) {
            return "High";
        }
        if (score >= 5) {
            return "Medium";
        }
        return "Low";
    }
}
