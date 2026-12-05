package mx.pollofiestero.repartidor;

import java.text.NumberFormat;
import java.util.Comparator;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Map;

record Delivery(String id, String folio, String colonia, String direccion, String referencias,
                Status status, long created, Long cents) {
    enum Status {
        READY("Listo"), PREPARING("En preparación");
        final String label;
        Status(String label) { this.label = label; }
    }
    static Delivery parse(String id, Map<String, Object> fields) {
        if (fields == null) return null;
        Status status = switch (text(fields, "estado")) {
            case "listo" -> Status.READY;
            case "preparando" -> Status.PREPARING;
            default -> null;
        };
        String folio = text(fields, "folio");
        if (status == null || folio.isEmpty() || id.isEmpty()) return null;
        long created = fields.get("creadoMs") instanceof Long n && n > 0 ? n : 0;
        Long cents = fields.get("cobrarCentavos") instanceof Long n && n >= 0 && n <= 100_000_000L ? n : null;
        return new Delivery(id, folio, text(fields, "colonia"), text(fields, "direccion"),
                            text(fields, "referencias"), status, created, cents);
    }
    private static String text(Map<String, Object> map, String key) {
        return map.get(key) instanceof String s ? s.trim() : "";
    }
    static final Comparator<Delivery> ORDER = Comparator.comparing(Delivery::status)
        .thenComparingLong(d -> d.created > 0 ? d.created : Long.MAX_VALUE)
        .thenComparing(Delivery::id);
    String payment() {
        if (cents == null) return "Cobro por confirmar con caja";
        if (cents == 0) return "Pagado · No cobrar";
        NumberFormat format = NumberFormat.getCurrencyInstance(new Locale("es", "MX"));
        return "Por cobrar: " + format.format(cents / 100.0);
    }
    static List<Delivery> demo(long current) {
        return Arrays.asList(
            new Delivery("demo-1", "0007", "Villa Fontana", "Calle de ejemplo 100", "Portón verde · ejemplo",
                Status.READY, current - 780_000, 20500L),
            new Delivery("demo-2", "0008", "Polígono Itzimná", "Calle de ejemplo 200", "Esquina · ejemplo",
                Status.READY, current - 480_000, 0L),
            new Delivery("demo-3", "0009", "Colonia de ejemplo", "Calle de ejemplo 300", "",
                Status.PREPARING, current - 180_000, null)
        );
    }
}
