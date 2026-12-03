package stage1.search;

public final class Top10 {
    public static final int CAPACITY = 10;

    private final int[] prices = new int[CAPACITY];
    private final int[] travelMinutes = new int[CAPACITY];
    private final int[] firstIds = new int[CAPACITY];
    private final int[] secondIds = new int[CAPACITY];
    private final int[] thirdIds = new int[CAPACITY];
    private int size;

    public void offer(int price, int minutes, int firstId, int secondId, int thirdId) {
        if (size == CAPACITY && price > prices[CAPACITY - 1]) {
            return;
        }
        int place = size;
        while (place > 0 && goesBefore(price, minutes, firstId, secondId, thirdId, place - 1)) {
            place--;
        }
        if (place == CAPACITY) {
            return;
        }
        int last = Math.min(size, CAPACITY - 1);
        for (int i = last; i > place; i--) {
            prices[i] = prices[i - 1];
            travelMinutes[i] = travelMinutes[i - 1];
            firstIds[i] = firstIds[i - 1];
            secondIds[i] = secondIds[i - 1];
            thirdIds[i] = thirdIds[i - 1];
        }
        prices[place] = price;
        travelMinutes[place] = minutes;
        firstIds[place] = firstId;
        secondIds[place] = secondId;
        thirdIds[place] = thirdId;
        if (size < CAPACITY) {
            size++;
        }
    }

    private boolean goesBefore(int price, int minutes, int firstId, int secondId, int thirdId, int place) {
        if (price != prices[place]) {
            return price < prices[place];
        }
        if (minutes != travelMinutes[place]) {
            return minutes < travelMinutes[place];
        }
        if (firstId != firstIds[place]) {
            return firstId < firstIds[place];
        }
        if (secondId != secondIds[place]) {
            return secondId < secondIds[place];
        }
        return thirdId < thirdIds[place];
    }

    public int priceLimit() {
        return size == CAPACITY ? prices[CAPACITY - 1] : Integer.MAX_VALUE;
    }

    public void addAll(Top10 other) {
        for (int i = 0; i < other.size; i++) {
            offer(other.prices[i], other.travelMinutes[i], other.firstIds[i], other.secondIds[i], other.thirdIds[i]);
        }
    }

    public int size() {
        return size;
    }

    public String line(int place) {
        StringBuilder text = new StringBuilder();
        text.append("  ").append(prices[place]).append(' ').append(travelMinutes[place]).append(' ').append(firstIds[place]);
        if (secondIds[place] >= 0) {
            text.append('-').append(secondIds[place]);
        }
        if (thirdIds[place] >= 0) {
            text.append('-').append(thirdIds[place]);
        }
        return text.toString();
    }
}
