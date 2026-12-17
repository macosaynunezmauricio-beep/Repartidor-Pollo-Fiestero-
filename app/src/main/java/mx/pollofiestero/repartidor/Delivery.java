package mx.pollofiestero.repartidor;

import java.text.NumberFormat;
import java.util.Comparator;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Map;

record Delivery(String id, String folio, String colonia, String direccion, String referencias,
                Status status, long created, Long cents) {
    // Caja 1.4.24 conserva la ficha legible para repartidores 0.2.2.
    private static final String WAIT = "Dirección pendiente · Espera a Caja";
    private static final String KITCHEN = "Listo en cocina · Dirección pendiente";
    private static final String CONTACT = "\nTeléfono de entrega · ";
    private static String street(String raw) {
        int line = raw.lastIndexOf(CONTACT);
        return (line < 0 ? raw : raw.substring(0, line)).trim();
    }
    String phone() {
        int line = direccion.lastIndexOf(CONTACT);
        if (line < 0 || !id.startsWith("caja-operativa-")) return "";
        String digits = direccion.substring(line + CONTACT.length());
        return digits.matches("[0-9]{10}") ? digits : "";
    }
    boolean kitchenReady() { return KITCHEN.equals(street(direccion)); }
    private static boolean pending(String raw) {
        String text = street(raw);
        return text.isEmpty() || WAIT.equals(text) || KITCHEN.equals(text);
    }
    boolean missingAddress() { return pending(direccion); }
    String address() { return missingAddress() ? "" : street(direccion); }
    String dispatchLabel() {
        if (missingAddress()) return kitchenReady() ? KITCHEN : "En preparación · Dirección pendiente";
        return status == Status.READY ? "Listo para recoger" : status.label;
    }
    // Evitar datos de entrega en registros de depuración.
    @Override public String toString() { return "Delivery(" + folio + ", " + status + ")"; }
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
        String address = text(fields, "direccion");
        if (id.startsWith("caja-operativa-") && pending(address)) status = Status.PREPARING;
        return new Delivery(id, folio, text(fields, "colonia"), address,
                            text(fields, "referencias"), status, created, cents);
    }
    private static String text(Map<String, Object> map, String key) {
        return map.get(key) instanceof String s ? s.trim() : "";
    }
    static final Comparator<Delivery> ORDER = Comparator.comparing(Delivery::status)
        .thenComparing(d -> !d.kitchenReady())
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
