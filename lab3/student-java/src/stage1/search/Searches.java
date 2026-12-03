package stage1.search;

import stage1.data.Data;

public final class Searches {
    private Searches() {
    }

    public static Search create(Data data, String[] args, int implArg) {
        String impl = args[implArg];
        int threads = args.length > implArg + 1 ? Integer.parseInt(args[implArg + 1]) : 1;
        int param = args.length > implArg + 2 ? Integer.parseInt(args[implArg + 2]) : 0;
        return switch (impl) {
            case "seq" -> new Seq(data);
            case "pool" -> new Pool(data, threads, param);
            case "fj" -> new ForkJoin(data, threads, param);
            default -> throw new IllegalArgumentException("unknown implementation " + impl);
        };
    }
}
