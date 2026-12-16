final class StandardPriorityCalculator extends PriorityCalculator {
    @Override
    protected int conditionPoints(Incident.Condition condition) {
        return switch (condition) {
            case INJURED -> 5;
            case TRAPPED -> 4;
            case ABANDONED -> 2;
            case DISPLACED -> 1;
        };
    }
}
