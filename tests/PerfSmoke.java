import com.yubi.bond.domain.*;
import java.math.BigDecimal;
import java.time.LocalDate;

/** Ad-hoc wall-clock timing (NOT a JMH benchmark; no statistical rigour). */
public class PerfSmoke {
    public static void main(String[] a) {
        BondPricer p = new BondPricer();
        BondSpec b = new BondSpec(new BigDecimal("100"), new BigDecimal("0.05"), 2,
                LocalDate.of(2036, 6, 15), DayCount.ACT_ACT_ICMA);
        LocalDate s = LocalDate.of(2026, 12, 6);
        for (int i = 0; i < 2000; i++) p.value(b, s, new BigDecimal("0.06")); // warm-up
        int n = 20000;
        long t0 = System.nanoTime();
        BigDecimal sink = BigDecimal.ZERO;
        for (int i = 0; i < n; i++) {
            sink = sink.add(p.value(b, s, new BigDecimal("0.06").add(BigDecimal.valueOf(i % 50, 4))).dirtyPrice());
        }
        double ms = (System.nanoTime() - t0) / 1e6;
        System.out.printf("%d full valuations (10y semi-annual, ~20 flows, incl. analytics): %.1f ms total, %.1f us each (checksum %s)%n",
                n, ms, ms * 1000 / n, sink.setScale(2, java.math.RoundingMode.HALF_UP));
        System.out.println("JVM: " + System.getProperty("java.vm.name") + " " + System.getProperty("java.version")
                + ", cores=" + Runtime.getRuntime().availableProcessors());
    }
}
