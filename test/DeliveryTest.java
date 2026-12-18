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
        check(legacy.mapQuery().equals("Calle 59 266, Esperanza, Mérida, Yucatán"));
        for (String s:List.of("Calle34 #252b 15 y 17 #","Calle 34 #252-B x 15 y 17","C.34 252b, Centro",
                "C 34 x 15 y 17 #252B","Calle34 entre 15 y 17 No. 252B","34 #252 b","Calle 34 Número 252B",
                "Calle 34 #252B, Centro, casa azul","Calle 34 #252b x15 y 17")) {
            var row=Delivery.parse(id,Map.of("estado","listo","folio","0001","colonia","Centro","direccion",s+phone));
            check(row.mapQuery().equals("Calle 34 252B, Centro, Mérida, Yucatán"));
            check(row.address().equals(s) && row.phone().equals("9990000001"));
        }
        check(MapAddress.shortForm("Calle 12-A #345C x 7","Zona").equals("Calle 12A 345C, Zona"));
        check(MapAddress.shortForm("C. 12 #345 x 7","Zona").equals("Calle 12 345, Zona"));
        check(MapAddress.shortForm("Av. 12 #345","Zona").equals("Avenida 12 345, Zona"));
        check(MapAddress.shortForm("C. 12 bis #345","Zona").equals("Calle 12 Bis 345, Zona"));
        for(String s:List.of("Calle 34 x 15 y 17", "Calle 34 entre 15 y 17", "Calle 34 15 y 17",
                "Calle 34 #252 #256", "S/N", "Av. Itzáes", "Calle 34", "Calle 34 #1234567890", ""))
            check(MapAddress.shortForm(s,"Centro").isEmpty());
        check(!legacy.mapQuery().contains("999")&&!legacy.mapQuery().contains("Portón"));
        check(Delivery.parse(id,Map.of("estado","listo","folio","0022",
            "direccion","Calle 1\r\nTelefono de entrega: 999 000 0003")).phone().equals("9990000003"));
        check(Delivery.parse(id,Map.of("estado","listo","folio","0022",
            "direccion","Calle 9990000004","referencias","9990000004")).phone().isEmpty());
        System.out.println("Bandeja, dirección pendiente, contacto y búsquedas sin datos privados verificadas.");
    }
}
