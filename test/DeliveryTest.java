package mx.pollofiestero.repartidor;
import java.util.List;
import java.util.Map;
public class DeliveryTest {
    static void check(boolean ok) { if (!ok) throw new AssertionError(); }
    public static void main(String[] args) {
        var list = Delivery.demo(System.currentTimeMillis()).stream().sorted(Delivery.ORDER).toList();
        check(list.stream().map(Delivery::folio).toList().equals(List.of("0007","0008","0009")));
        check(list.get(0).payment().contains("205") && list.get(1).payment().contains("No cobrar"));
        check(list.get(2).payment().contains("confirmar"));
        check(Delivery.parse("id", Map.of("estado","anulado","folio","0001")) == null);
        check(Delivery.parse("id", Map.of("estado","entregado","folio","0001")) == null);
        check(Delivery.parse("id", Map.of("estado","listo","folio","   ")) == null);
        check(Delivery.parse("id", Map.of("estado","listo","folio","0010","cobrarCentavos",-1L)).cents() == null);
        check(Delivery.parse("id", Map.of("estado","listo","folio","0010","cobrarCentavos",1000.7)).cents() == null);
        String id = "caja-operativa-12345678";
        String phone = "\nTeléfono de entrega · 9990000001";
        var pending = Delivery.parse(id, Map.of("folio","0022","estado","preparando",
            "direccion","Dirección pendiente · Espera a Caja" + phone));
        check(pending.missingAddress() && !pending.kitchenReady() && pending.status()==Delivery.Status.PREPARING);
        check(pending.phone().equals("9990000001") && pending.address().isEmpty());
        var readyInKitchen = Delivery.parse(id, Map.of("folio","0022","estado","preparando",
            "direccion","Listo en cocina · Dirección pendiente" + phone));
        check(readyInKitchen.kitchenReady() && readyInKitchen.missingAddress());
        check(readyInKitchen.dispatchLabel().contains("Dirección pendiente"));
        check(Delivery.ORDER.compare(readyInKitchen,pending)<0);
        var available = Delivery.parse(id, Map.of("folio","0022","estado","listo",
            "direccion","Calle de prueba" + phone));
        check(available.status()==Delivery.Status.READY && available.address().equals("Calle de prueba"));
        check(available.dispatchLabel().equals("Listo para recoger"));
        check(available.phone().equals("9990000001") && !available.toString().contains("9990000001"));
        check(Delivery.ORDER.compare(available,readyInKitchen)<0);
        check(Delivery.parse(id,Map.of("estado","listo","folio","0022","direccion","")).status()==Delivery.Status.PREPARING);
        check(Delivery.parse(id,Map.of("estado","listo","folio","0022","direccion","Calle"+phone+"#")).phone().isEmpty());
        check(Delivery.parse("caja-piloto-12345678",Map.of("estado","listo","folio","0022","direccion","Calle"+phone)).phone().isEmpty());
        check(Delivery.parse(id,Map.of("estado","listo","folio","0022","direccion","Calle 1")).phone().isEmpty());
        check(pending.destination().isEmpty() && readyInKitchen.mapQuery().isEmpty());
        var legacy = Delivery.parse(id,Map.of("folio","0023","estado","listo","colonia","Esperanza",
            "direccion","Calle 59 #266 x 14  Teléfono de entrega · +52 (999) 000-0002","referencias","Portón azul"));
        check(legacy.phone().equals("9990000002"));
        check(legacy.destination().equals("Calle 59 #266 x 14, Esperanza"));
        check(legacy.mapQuery().equals(legacy.destination()+", Mérida, Yucatán, México"));
        check(!legacy.mapQuery().contains("999")&&!legacy.mapQuery().contains("Portón"));
        check(Delivery.parse(id,Map.of("estado","listo","folio","0022",
            "direccion","Calle 1\r\nTelefono de entrega: 999 000 0003")).phone().equals("9990000003"));
        check(Delivery.parse(id,Map.of("estado","listo","folio","0022",
            "direccion","Calle 9990000004","referencias","9990000004")).phone().isEmpty());
        System.out.println("Bandeja, dirección pendiente, contacto y búsquedas sin datos privados verificadas.");
    }
}
