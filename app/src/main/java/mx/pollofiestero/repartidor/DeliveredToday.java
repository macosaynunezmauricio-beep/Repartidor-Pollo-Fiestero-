package mx.pollofiestero.repartidor;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Comparator;
import java.util.Locale;
import java.util.Map;

record DeliveredToday(String folio, long atMs, long fee, long due) {
    static final ZoneId ZONE = ZoneId.of("America/Merida");
    static final Comparator<DeliveredToday> RECENT =
        Comparator.comparingLong(DeliveredToday::atMs).reversed().thenComparing(DeliveredToday::folio);
    static String day(long now) { return Instant.ofEpochMilli(now).atZone(ZONE).toLocalDate().toString(); }
    String hour() {
        return DateTimeFormatter.ofPattern("HH:mm", new Locale("es", "MX"))
            .format(Instant.ofEpochMilli(atMs).atZone(ZONE));
    }
    static DeliveredToday parse(Map<String,Object> m, String targetDay) {
        if (m == null || !(m.get("folio") instanceof String f) || !f.matches("[0-9]{4,10}")) return null;
        long when = integer(m.get("entregadoMs")), fee = integer(m.get("comisionCentavos")), due = integer(m.get("porCobrarCentavos"));
        if (when <= 0 || fee < 0 || fee > 100_000 || due < 0 || due > 1_000_000 ||
            !targetDay.equals(m.get("dia")) || !targetDay.equals(day(when))) return null;
        return new DeliveredToday(f, when, fee, due);
    }
    static String money(long cents) {
        return "$" + BigDecimal.valueOf(cents, 2).stripTrailingZeros().toPlainString();
    }
    private static long integer(Object n) {
        return n instanceof Long || n instanceof Integer ? ((Number)n).longValue() : -1;
    }
}
