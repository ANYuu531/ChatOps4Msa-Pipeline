package ntou.soselab.chatops4msa.Service.DependencyAnalysis.Qa;

import ntou.soselab.chatops4msa.Service.DependencyAnalysis.Qa.CalibrationSupport.EmbeddingCache;
import ntou.soselab.chatops4msa.Service.NLPService.EmbeddingClient;
import org.json.JSONObject;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Properties;
import java.util.Set;
import java.util.function.IntFunction;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Why four rows of the top-k ablation moved between 2026-09-21 and the 2026-11-27 re-run
 * (EMBEDDING and RRF at k=2 and k=16), when the archive, the labels and the retrieval
 * code are the same. The suspect is the question vectors: the chunk vectors are stored
 * in the archive, the question vectors are fetched again whenever the cache is gone.
 *
 * Three checks, each of which can fail to support that:
 * <ol>
 *   <li>embed the questions several times now and see whether the vectors, and the
 *       table, differ from one call to the next;</li>
 *   <li>at each cut-off, how far apart are the passage just inside and the one just
 *       outside — is that less than the vectors move;</li>
 *   <li>search for the swaps of two neighbouring passages in the embedding ranking that
 *       turn today's table into the 9/21 one, row for row, for both rankers.</li>
 * </ol>
 * Runs with {@code -Dqa.topk.drift=true -Dqa.archive=<the 9/21 archive>}; real embeddings.
 */
public class TopKDriftProbeTest {

    static final String THEN_CSV = "docs/experiments/2026-09-21/topk-ablation.csv";
    /** How many times to embed the questions anew; 0 works from the cache alone and calls nothing. */
    static final int FRESH_CALLS = Integer.getInteger("qa.topk.fresh", 3);

    record Corpus(List<TextChunk> chunks, List<String> questions, List<Set<Integer>> relevant, int budget, List<Integer> ks) {
    }

    /** The ablation's own aggregation: one csv row per k, from a ranking per question. */
    static Map<Integer, String> rows(Corpus c, String mode, IntFunction<List<Integer>> ranking) {
        Map<Integer, String> out = new LinkedHashMap<>();
        for (int k : c.ks()) {
            double sumRecall = 0, sumRr = 0, sumHit = 0, sumChars = 0, sumPrecision = 0, sumPassages = 0;
            int n = 0;
            for (int q = 0; q < c.questions().size(); q++) {
                Set<Integer> rel = c.relevant().get(q);
                if (rel.isEmpty()) continue;
                List<Integer> got = ChunkRetrieverTopKAblationTest.select(c.chunks(), ranking.apply(q), k, c.budget());
                double rr = ChunkRetrieverTopKAblationTest.reciprocalRank(got, rel);
                int chars = 0, hits = 0;
                for (int i : got) {
                    chars += c.chunks().get(i).render().length();
                    if (rel.contains(i)) hits++;
                }
                sumRecall += ChunkRetrieverTopKAblationTest.recall(got, rel);
                sumRr += rr;
                sumHit += rr > 0 ? 1 : 0;
                sumChars += chars;
                sumPassages += got.size();
                sumPrecision += got.isEmpty() ? 0 : (double) hits / got.size();
                n++;
            }
            if (n > 0) out.put(k, CalibrationSupport.csvRow(mode, k, n, sumRecall / n, sumRr / n, sumHit / n,
                    sumPrecision / n, sumPassages / n, sumChars / n).trim());
        }
        return out;
    }

    /** {@link ChunkRetriever#retrieve}'s fusion, over rankings handed in so one of them can be altered. */
    static List<Integer> fuse(List<Integer> lexical, List<Integer> semantic) {
        Map<Integer, Double> fused = new HashMap<>();
        for (int rank = 0; rank < lexical.size(); rank++) fused.merge(lexical.get(rank), 1.0 / (60 + rank + 1), Double::sum);
        for (int rank = 0; rank < semantic.size(); rank++) fused.merge(semantic.get(rank), 1.0 / (60 + rank + 1), Double::sum);
        List<Map.Entry<Integer, Double>> ranked = new ArrayList<>(fused.entrySet());
        ranked.sort((a, b) -> {
            int byScore = Double.compare(b.getValue(), a.getValue());
            return byScore != 0 ? byScore : Integer.compare(a.getKey(), b.getKey());
        });
        List<Integer> out = new ArrayList<>();
        for (Map.Entry<Integer, Double> e : ranked) out.add(e.getKey());
        return out;
    }

    static List<Integer> ksThatDiffer(Map<Integer, String> rows, Map<String, String> then, String mode) {
        List<Integer> out = new ArrayList<>();
        for (Map.Entry<Integer, String> e : rows.entrySet()) {
            if (!e.getValue().equals(then.get(mode + "," + e.getKey()))) out.add(e.getKey());
        }
        return out;
    }

    /** One swap of neighbours in a question's embedding ranking. */
    record Swap(int question, int position) {
    }

    static List<List<Integer>> withSwaps(List<List<Integer>> semantic, List<Swap> swaps) {
        List<List<Integer>> out = new ArrayList<>();
        for (List<Integer> s : semantic) out.add(new ArrayList<>(s));
        for (Swap s : swaps) Collections.swap(out.get(s.question()), s.position(), s.position() + 1);
        return out;
    }

    @Test
    void whyFourRowsMovedSinceSeptember() throws Exception {
        Assumptions.assumeTrue(Boolean.getBoolean("qa.topk.drift"), "pass -Dqa.topk.drift=true to run");
        String archivePath = System.getProperty("qa.archive", "");
        Assumptions.assumeTrue(!archivePath.isBlank(), "pass -Dqa.archive=<the 9/21 archive>");
        ReportArchive archive = ReportArchive.fromJson(new JSONObject(Files.readString(Path.of(archivePath))));
        List<TextChunk> chunks = archive.chunks;
        Assumptions.assumeTrue(archive.hasEmbeddings(), "the archive has no chunk vectors");

        List<String> questions = new ArrayList<>();
        List<Set<Integer>> relevant = new ArrayList<>();
        for (String[] cols : CalibrationSupport.readTsv(CalibrationSupport.LABELS_RESOURCE, "question")) {
            if (cols.length < 2) continue;
            questions.add(cols[0].trim());
            relevant.add(ChunkRetrieverTopKAblationTest.relevant(chunks, List.of(cols[1].split("\\|"))));
        }
        List<Integer> ks = new ArrayList<>();
        for (int k : ChunkRetrieverTopKAblationTest.KS) if (k < chunks.size()) ks.add(k);
        ks.add(chunks.size());
        Corpus c = new Corpus(chunks, questions, relevant, ChunkRetrieverTopKAblationTest.passageBudget(), ks);

        Map<String, String> then = new HashMap<>();
        for (String line : Files.readAllLines(Path.of(System.getProperty("qa.topk.then", THEN_CSV)))) {
            String[] cols = line.split(",");
            if (cols.length > 2) then.put(cols[0] + "," + cols[1], line.trim());
        }

        // Vector sets: what the cache holds (what the 11/27 run used, if the cache is that one), then fresh calls.
        Properties p = CalibrationSupport.applicationProperties();
        EmbeddingClient client = CalibrationSupport.clientOrNull(p);
        Map<String, List<double[]>> sets = new LinkedHashMap<>();
        List<double[]> cached = new EmbeddingCache(CalibrationSupport.CACHE_FILE, CalibrationSupport.embeddingModel(p), null).embed(questions);
        if (cached != null) sets.put("cache", cached);
        Assumptions.assumeTrue(cached != null || (client != null && FRESH_CALLS > 0), "no cached question vectors and no fresh calls possible");
        if (client == null && FRESH_CALLS > 0) System.out.println("[WARNING] no openai.api.key: fresh calls will fail");
        for (int i = 1; i <= FRESH_CALLS; i++) {
            List<double[]> fresh = client.embed(questions);
            Assumptions.assumeTrue(fresh != null && fresh.size() == questions.size(), "embedding call failed");
            sets.put("fresh-" + i, fresh);
            Thread.sleep(2000);
        }

        StringBuilder md = new StringBuilder("# Why four top-k rows moved since 2026-09-21\n\n");
        md.append("- archive: `").append(archivePath).append("`, ").append(chunks.size()).append(" chunks (their vectors are stored in the archive and do not change)\n");
        md.append("- question vectors: `").append(CalibrationSupport.embeddingModel(p)).append("`; ")
                .append(cached == null ? "the cache does not hold these questions" : "`cache` = what target/qa-calibration/embeddings-cache.json holds")
                .append("; `fresh-N` = a new API call made in this run\n");
        md.append("- 9/21 table: `").append(System.getProperty("qa.topk.then", THEN_CSV)).append("`\n\n");

        // 1. Does the table depend on which call the vectors came from?
        md.append("## 1. The same questions embedded again\n\n");
        md.append("| vectors | EMBEDDING rows unlike 9/21 (k) | RRF rows unlike 9/21 (k) | EMBEDDING k=2 | EMBEDDING k=16 | RRF k=2 | RRF k=16 |\n|---|---|---|---|---|---|---|\n");
        Map<String, List<List<Integer>>> semanticOf = new LinkedHashMap<>();
        List<List<Integer>> lexical = new ArrayList<>();
        for (String q : questions) lexical.add(ChunkRetriever.rankLexical(chunks, q));
        for (Map.Entry<String, List<double[]>> set : sets.entrySet()) {
            List<List<Integer>> semantic = new ArrayList<>();
            for (double[] v : set.getValue()) semantic.add(ChunkRetriever.rankSemantic(chunks, v));
            semanticOf.put(set.getKey(), semantic);
            Map<Integer, String> emb = rows(c, "EMBEDDING", semantic::get);
            Map<Integer, String> rrf = rows(c, "RRF", q -> fuse(lexical.get(q), semantic.get(q)));
            // The fusion above must be production's, or nothing below means anything.
            for (int q = 0; q < questions.size(); q++) {
                assertEquals(ChunkRetrieverTopKAblationTest.fusedOrder(chunks, questions.get(q), set.getValue().get(q)),
                        fuse(lexical.get(q), semantic.get(q)), "fusion differs from ChunkRetriever on: " + questions.get(q));
            }
            md.append("| ").append(set.getKey()).append(" | ").append(ksThatDiffer(emb, then, "EMBEDDING")).append(" | ")
                    .append(ksThatDiffer(rrf, then, "RRF")).append(" | ").append(cells(emb.get(2))).append(" | ").append(cells(emb.get(16)))
                    .append(" | ").append(cells(rrf.get(2))).append(" | ").append(cells(rrf.get(16))).append(" |\n");
        }
        md.append("| 9/21 | — | — | ").append(cells(then.get("EMBEDDING,2"))).append(" | ").append(cells(then.get("EMBEDDING,16")))
                .append(" | ").append(cells(then.get("RRF,2"))).append(" | ").append(cells(then.get("RRF,16"))).append(" |\n");
        md.append("\nCells are recall / average context characters.\n\n");

        // How much the vectors, and the passage scores, move between calls.
        List<String> names = new ArrayList<>(sets.keySet());
        double minCos = 1, maxScoreMove = 0;
        int questionsWhoseVectorMoved = 0, questionsWhoseRankingMoved = 0;
        for (int q = 0; q < questions.size(); q++) {
            boolean vectorMoved = false, rankingMoved = false;
            for (int a = 0; a < names.size(); a++) {
                for (int b = a + 1; b < names.size(); b++) {
                    double[] va = sets.get(names.get(a)).get(q), vb = sets.get(names.get(b)).get(q);
                    double cos = ChunkRetriever.cosine(va, vb);
                    minCos = Math.min(minCos, cos);
                    if (!java.util.Arrays.equals(va, vb)) vectorMoved = true;
                    if (!semanticOf.get(names.get(a)).get(q).equals(semanticOf.get(names.get(b)).get(q))) rankingMoved = true;
                    for (TextChunk chunk : chunks) {
                        if (chunk.embedding == null) continue;
                        maxScoreMove = Math.max(maxScoreMove, Math.abs(ChunkRetriever.cosine(va, chunk.embedding) - ChunkRetriever.cosine(vb, chunk.embedding)));
                    }
                }
            }
            if (vectorMoved) questionsWhoseVectorMoved++;
            if (rankingMoved) questionsWhoseRankingMoved++;
        }
        md.append(String.format(Locale.ROOT, "Across the %d vector sets: %d of %d questions got a vector that is not bit-identical from one set to another; "
                        + "lowest cosine between two vectors of the same question %.6f; largest change in a question–passage score %.6f; "
                        + "the embedding ranking of the passages changed for %d questions.%n%n",
                names.size(), questionsWhoseVectorMoved, questions.size(), minCos, maxScoreMove, questionsWhoseRankingMoved));

        // 1b. What survives the movement: the recall curve per vector set, and the two conclusions drawn from it.
        md.append("## 1b. The curve across the vector sets\n\n");
        md.append("| vectors | k chosen by rule v3 (RRF) | RRF recall stops rising at k | RRF recall there | EMBEDDING recall stops rising at k | EMBEDDING recall there |\n|---|---|---|---|---|---|\n");
        Map<String, Map<Integer, double[]>> recallRange = new LinkedHashMap<>();   // mode -> k -> {min, max}
        for (Map.Entry<String, List<List<Integer>>> set : semanticOf.entrySet()) {
            List<List<Integer>> sem = set.getValue();
            Map<Integer, String> emb = rows(c, "EMBEDDING", sem::get);
            Map<Integer, String> rrf = rows(c, "RRF", q -> fuse(lexical.get(q), sem.get(q)));
            List<ChunkRetrieverTopKAblationTest.Point> curve = new ArrayList<>();
            for (Map.Entry<Integer, String> e : rrf.entrySet()) {
                curve.add(new ChunkRetrieverTopKAblationTest.Point(e.getKey(), column(e.getValue(), 3), column(e.getValue(), 8)));
            }
            for (Map.Entry<String, Map<Integer, String>> mode : Map.of("EMBEDDING", emb, "RRF", rrf).entrySet()) {
                for (Map.Entry<Integer, String> e : mode.getValue().entrySet()) {
                    double r = column(e.getValue(), 3);
                    recallRange.computeIfAbsent(mode.getKey(), m -> new LinkedHashMap<>())
                            .merge(e.getKey(), new double[]{r, r}, (x, y) -> new double[]{Math.min(x[0], y[0]), Math.max(x[1], y[1])});
                }
            }
            md.append("| ").append(set.getKey()).append(" | ").append(ChunkRetrieverTopKAblationTest.selectK(curve, c.budget())).append(" | ")
                    .append(plateau(rrf)).append(" | ").append(cells(rrf.get(plateau(rrf))).split(" / ")[0]).append(" | ")
                    .append(plateau(emb)).append(" | ").append(cells(emb.get(plateau(emb))).split(" / ")[0]).append(" |\n");
        }
        md.append("\nRecall at each k, lowest – highest over the ").append(names.size()).append(" vector sets (9/21's value in brackets):\n\n| k | EMBEDDING | RRF |\n|---|---|---|\n");
        for (int k : c.ks()) {
            md.append("| ").append(k);
            for (String mode : List.of("EMBEDDING", "RRF")) {
                double[] range = recallRange.get(mode).get(k);
                String was = then.get(mode + "," + k);
                md.append(String.format(Locale.ROOT, " | %.3f – %.3f (%s)", range[0], range[1], was == null ? "—" : was.split(",")[3]));
            }
            md.append(" |\n");
        }
        md.append('\n');

        // 2 and 3 work from one set: the cache when there is one (the 11/27 run), else the first fresh call.
        String base = names.get(0);
        List<double[]> vectors = sets.get(base);
        List<List<Integer>> semantic = semanticOf.get(base);
        md.append("## 2. How close the cut-offs are (vectors: `").append(base).append("`, embedding ranking)\n\n");
        md.append("| question | k | last passage in | score | first passage out | score | gap | relevant in / out |\n|---|---|---|---|---|---|---|---|\n");
        for (int k : new int[]{2, 16}) {
            for (int q = 0; q < questions.size(); q++) {
                if (relevant.get(q).isEmpty() || semantic.get(q).size() <= k) continue;
                int in = semantic.get(q).get(k - 1), out = semantic.get(q).get(k);
                double sIn = ChunkRetriever.cosine(vectors.get(q), chunks.get(in).embedding), sOut = ChunkRetriever.cosine(vectors.get(q), chunks.get(out).embedding);
                if (sIn - sOut > Math.max(maxScoreMove, 0.002)) continue;
                md.append(String.format(Locale.ROOT, "| %s | %d | #%d %s | %.5f | #%d %s | %.5f | %.5f | %s / %s |%n", questions.get(q), k,
                        in, ChunkRetrieverTopKAblationTest.heading(chunks.get(in)), sIn, out, ChunkRetrieverTopKAblationTest.heading(chunks.get(out)), sOut,
                        sIn - sOut, relevant.get(q).contains(in), relevant.get(q).contains(out)));
            }
        }
        md.append(String.format(Locale.ROOT, "%nListed: cut-offs where the two passages are within %.5f of each other (the larger of the score change seen above and 0.002).%n%n",
                Math.max(maxScoreMove, 0.002)));

        // 3. Which neighbour swaps turn this table into the 9/21 one.
        md.append("## 3. Swaps that reproduce the 9/21 table (vectors: `").append(base).append("`)\n\n");
        int baseline = ksThatDiffer(rows(c, "EMBEDDING", semantic::get), then, "EMBEDDING").size();
        List<Swap> helpful = new ArrayList<>();
        for (int q = 0; q < questions.size(); q++) {
            if (relevant.get(q).isEmpty()) continue;
            for (int j = 0; j + 1 < semantic.get(q).size(); j++) {
                List<List<Integer>> swapped = withSwaps(semantic, List.of(new Swap(q, j)));
                if (ksThatDiffer(rows(c, "EMBEDDING", swapped::get), then, "EMBEDDING").size() < baseline) helpful.add(new Swap(q, j));
            }
        }
        md.append("EMBEDDING rows unlike 9/21 before any swap: ").append(baseline).append(". Single swaps of two neighbouring passages that bring a row back: ")
                .append(helpful.size()).append(".\n\n");
        md.append("| question | ranks swapped | passages | their scores | gap |\n|---|---|---|---|---|\n");
        for (Swap s : helpful) {
            int a = semantic.get(s.question()).get(s.position()), b = semantic.get(s.question()).get(s.position() + 1);
            double sa = ChunkRetriever.cosine(vectors.get(s.question()), chunks.get(a).embedding), sb = ChunkRetriever.cosine(vectors.get(s.question()), chunks.get(b).embedding);
            md.append(String.format(Locale.ROOT, "| %s | %d ↔ %d | #%d %s ↔ #%d %s | %.5f, %.5f | %.5f |%n", questions.get(s.question()),
                    s.position() + 1, s.position() + 2, a, ChunkRetrieverTopKAblationTest.heading(chunks.get(a)), b, ChunkRetrieverTopKAblationTest.heading(chunks.get(b)), sa, sb, sa - sb));
        }
        md.append("\nSets of those swaps after which the whole table equals 9/21:\n\n");
        int reproduced = 0;
        List<List<Swap>> combos = new ArrayList<>();
        for (Swap s : helpful) combos.add(List.of(s));
        for (int a = 0; a < helpful.size(); a++) for (int b = a + 1; b < helpful.size(); b++) combos.add(List.of(helpful.get(a), helpful.get(b)));
        for (List<Swap> combo : combos) {
            if (combo.size() == 2 && combo.get(0).question() == combo.get(1).question()
                    && Math.abs(combo.get(0).position() - combo.get(1).position()) <= 1) continue;
            List<List<Integer>> swapped = withSwaps(semantic, combo);
            List<Integer> emb = ksThatDiffer(rows(c, "EMBEDDING", swapped::get), then, "EMBEDDING");
            List<Integer> rrf = ksThatDiffer(rows(c, "RRF", q -> fuse(lexical.get(q), swapped.get(q))), then, "RRF");
            if (!emb.isEmpty()) continue;
            reproduced++;
            StringBuilder what = new StringBuilder();
            for (Swap s : combo) what.append(what.length() == 0 ? "" : " + ").append("「").append(questions.get(s.question())).append("」 ranks ")
                    .append(s.position() + 1).append("↔").append(s.position() + 2);
            md.append("- ").append(what).append(": EMBEDDING all ").append(c.ks().size()).append(" rows equal 9/21; RRF ")
                    .append(rrf.isEmpty() ? "all " + c.ks().size() + " rows equal 9/21 too" : "still differs at k=" + rrf).append('\n');
        }
        if (reproduced == 0) md.append("- none: one or two neighbour swaps do not reproduce the 9/21 EMBEDDING table.\n");

        Files.createDirectories(CalibrationSupport.OUT_DIR);
        Files.writeString(CalibrationSupport.OUT_DIR.resolve("topk-drift.md"), md.toString());
        System.out.println(md);
    }

    static double column(String row, int index) {
        return Double.parseDouble(row.split(",")[index]);
    }

    /** The smallest k whose recall is already the curve's last value: past it, more passages add nothing. */
    static int plateau(Map<Integer, String> rows) {
        double last = Double.NaN;
        for (String row : rows.values()) last = column(row, 3);
        for (Map.Entry<Integer, String> e : rows.entrySet()) if (column(e.getValue(), 3) >= last) return e.getKey();
        return -1;
    }

    /** "recall / chars" out of a csv row. */
    private static String cells(String row) {
        if (row == null) return "—";
        String[] cols = row.split(",");
        return cols[3] + " / " + cols[8];
    }

    // ---------- offline ----------

    @Test
    void theRowsAndTheFusionAreTheAblationsOwn() {
        List<TextChunk> chunks = new ArrayList<>();
        chunks.add(new TextChunk("r#0", "report", "Component: frontend", "frontend calls userservice for login."));
        chunks.add(new TextChunk("r#1", "report", "Component: contacts", "frontend calls contacts."));
        chunks.add(new TextChunk("r#2", "report", "5. Infrastructure Dependencies", "userservice uses accounts-db."));
        chunks.get(0).embedding = new double[]{1, 0};
        chunks.get(1).embedding = new double[]{0.8, 0.2};
        chunks.get(2).embedding = new double[]{0, 1};
        String question = "who does frontend call for userservice login?";
        double[] v = {0.9, 0.1};
        List<Integer> semantic = ChunkRetriever.rankSemantic(chunks, v);
        assertEquals(ChunkRetrieverTopKAblationTest.fusedOrder(chunks, question, v), fuse(ChunkRetriever.rankLexical(chunks, question), semantic));

        Corpus c = new Corpus(chunks, List.of(question), List.of(Set.of(1)), 24000, List.of(1, 2));
        Map<Integer, String> rows = rows(c, "EMBEDDING", q -> semantic);
        assertEquals("EMBEDDING,1,1,0.000,0.000,0.000,0.000,1.000," + CalibrationSupport.fmt(chunks.get(0).render().length()), rows.get(1));
        assertEquals(List.of(1), ksThatDiffer(rows, Map.of("EMBEDDING,2", rows.get(2)), "EMBEDDING"));
        // Swapping the first two puts the relevant passage first.
        List<List<Integer>> swapped = withSwaps(List.of(semantic), List.of(new Swap(0, 0)));
        assertEquals(List.of(1, 0, 2), swapped.get(0));
        assertEquals(List.of(0, 1, 2), semantic);
        assertEquals(2, plateau(Map.of(1, "EMBEDDING,1,1,0.000", 2, "EMBEDDING,2,1,1.000").entrySet().stream()
                .sorted(Map.Entry.comparingByKey()).collect(LinkedHashMap::new, (m, e) -> m.put(e.getKey(), e.getValue()), Map::putAll)));
    }
}
