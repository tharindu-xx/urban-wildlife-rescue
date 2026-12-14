
final class StandardPriorityCalculator extends PriorityCalculator {
    protected int conditionPoints(Incident$Condition var1) {
        byte var10000;
        switch (var1) {
            case INJURED -> var10000 = 5;
            case TRAPPED -> var10000 = 4;
            case ABANDONED -> var10000 = 2;
            case DISPLACED -> var10000 = 1;
            default -> throw new MatchException((String)null, (Throwable)null);
        }

        return var10000;
    }
}
