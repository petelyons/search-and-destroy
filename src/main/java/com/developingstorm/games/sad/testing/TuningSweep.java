package com.developingstorm.games.sad.testing;

import com.developingstorm.games.hexboard.HexBoardMap;
import com.developingstorm.games.sad.Player;
import com.developingstorm.games.sad.brain.AIConfiguration;
import com.developingstorm.games.sad.brain.Tuning;
import com.developingstorm.games.sad.mapgen.MapGenerator;
import com.developingstorm.games.sad.mapgen.MapSize;
import com.developingstorm.util.RandomUtil;
import java.util.ArrayList;
import java.util.List;

/**
 * Plays robots with one {@link Tuning} value against default robots and reports how the value
 * fares. Every seed is played twice, the tuned robot on each side, so map and start position
 * luck cancels out. Most games hit the turn limit, so the main score is the tuned robot's
 * share of the two players' cities at the end (50% = no better than the default).
 */
public final class TuningSweep {

    private TuningSweep() {}

    /** One value's results. */
    static final class Score {
        final double value;
        int games;
        int wins;
        int losses;
        double shareSum;
        double shareSqSum;
        double citiesSum;

        Score(double value) {
            this.value = value;
        }

        void add(int ours, int theirs, Integer winner, int ourSide) {
            games++;
            double share = ours + theirs == 0 ? 0.5 : (double) ours / (ours + theirs);
            shareSum += share;
            shareSqSum += share * share;
            citiesSum += ours;
            if (winner != null) {
                if (winner == ourSide) wins++; else losses++;
            }
        }

        double meanShare() {
            return games == 0 ? 0 : shareSum / games;
        }

        /** Standard error of the mean share. */
        double shareSe() {
            if (games < 2) return 0;
            double mean = meanShare();
            double var = (shareSqSum - games * mean * mean) / (games - 1);
            return Math.sqrt(Math.max(0, var) / games);
        }
    }

    static void run(String[] args) throws Exception {
        String param = null;
        String values = null;
        int games = 6;
        int turnLimit = 150;
        String mapName = "MedMap";
        long seed = 1000;
        for (int i = 1; i < args.length; i++) {
            String a = args[i];
            if (i + 1 >= args.length) {
                throw new IllegalArgumentException("Missing value for " + a);
            }
            String v = args[++i];
            switch (a) {
                case "--param": param = v; break;
                case "--values": values = v; break;
                case "--games": games = Integer.parseInt(v); break;
                case "--turn-limit": turnLimit = Integer.parseInt(v); break;
                case "--map": mapName = v; break;
                case "--seed": seed = Long.parseLong(v); break;
                default: throw new IllegalArgumentException("Unknown option: " + a);
            }
        }
        if (param == null) {
            throw new IllegalArgumentException("sweep needs --param NAME (or all)");
        }

        List<Tuning> knobs = new ArrayList<>();
        if (param.equalsIgnoreCase("all")) {
            knobs.addAll(List.of(Tuning.values()));
        } else {
            knobs.add(Tuning.valueOf(param));
        }

        System.out.println("Tuning sweep: " + games + " seeds x 2 sides, map " + mapName
            + ", turn limit " + turnLimit + ", seed " + seed);
        for (Tuning knob : knobs) {
            List<Double> tried = values != null && knobs.size() == 1 ? parse(values) : defaultsFor(knob);
            System.out.println();
            System.out.println(knob + " (default " + fmt(knob.getDefault()) + "): " + knob.getDescription());
            System.out.printf("  %-8s %8s %7s %8s %6s %6s%n", "value", "share", "±se", "cities", "wins", "losses");
            for (double value : tried) {
                Score s = play(knob, value, games, turnLimit, mapName, seed);
                System.out.printf("  %-8s %7.1f%% %6.1f%% %8.1f %6d %6d%s%n", fmt(value),
                    100 * s.meanShare(), 100 * s.shareSe(), s.citiesSum / s.games, s.wins, s.losses,
                    value == knob.getDefault() ? "   (default)" : "");
            }
        }
    }

    private static Score play(Tuning knob, double value, int games, int turnLimit, String mapName,
                              long seed) throws Exception {
        Score score = new Score(value);
        for (int g = 0; g < games; g++) {
            for (int side = 1; side <= 2; side++) {
                AIConfiguration tuned = new AIConfiguration(knob + "=" + fmt(value));
                tuned.setTuning(knob, value);
                AIConfiguration plain = new AIConfiguration("default");

                RandomUtil.setSeed(seed + g);
                HexBoardMap map = mapName.equalsIgnoreCase("generated")
                    ? MapGenerator.generate(MapSize.MEDIUM)
                    : AITestCLI.loadMap(mapName);
                HeadlessGameRunner runner = new HeadlessGameRunner(map, AITestCLI.createContext(map),
                    turnLimit, side == 1 ? tuned : plain, side == 1 ? plain : tuned);
                runner.setQuiet(true);
                HeadlessGameRunner.GameResult r = runner.run();
                Player[] players = runner.getGame().getPlayers();
                int ours = players[side - 1].getCities().size();
                int theirs = players[2 - side].getCities().size();
                score.add(ours, theirs, r.getWinnerPlayerNumber(), side);
            }
        }
        return score;
    }

    /** Half, the default, and one and a half times it (whole numbers for whole-number knobs). */
    private static List<Double> defaultsFor(Tuning knob) {
        double d = knob.getDefault();
        boolean whole = d == Math.rint(d);
        List<Double> out = new ArrayList<>();
        for (double f : new double[] {0.5, 1.0, 1.5}) {
            double v = whole ? Math.max(1, Math.round(d * f)) : d * f;
            if (!out.contains(v)) out.add(v);
        }
        return out;
    }

    private static List<Double> parse(String csv) {
        List<Double> out = new ArrayList<>();
        for (String s : csv.split(",")) {
            out.add(Double.parseDouble(s.trim()));
        }
        return out;
    }

    private static String fmt(double v) {
        return v == Math.rint(v) ? String.valueOf((long) v) : String.valueOf(v);
    }
}
