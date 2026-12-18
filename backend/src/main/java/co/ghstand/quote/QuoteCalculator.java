package co.ghstand.quote;
import java.math.*;
import java.util.*;
import static co.ghstand.quote.Models.*;

public final class QuoteCalculator {
  private QuoteCalculator() {}
  public static BigDecimal rate(String value) {
    if (value == null || value.isBlank()) return BigDecimal.ZERO;
    String text=value.trim().replace(',', '.');
    if (!text.matches("[0-9]+(\\.[0-9]{1,6})?")) throw new IllegalArgumentException("Tasa inválida: usa decimal, por ejemplo 0,10");
    BigDecimal r=new BigDecimal(text);
    if (r.compareTo(BigDecimal.ONE)>0) throw new IllegalArgumentException("Tasa fuera de rango (0 a 1)");
    return r;
  }
  static long rounded(BigDecimal amount) { return amount.setScale(0,RoundingMode.HALF_UP).longValueExact(); }
  public static Item item(ItemInput input) {
    if (input==null || input.description()==null || input.description().isBlank() || input.description().length()>10000)
      throw new IllegalArgumentException("Descripción obligatoria (máx. 10.000 caracteres)");
    if(input.quantity()==null || input.quantity()<1 || input.quantity()>10000) throw new IllegalArgumentException("Cantidad: 1 a 10.000");
    if(input.baseUnitPrice()==null || input.baseUnitPrice()<0 || input.baseUnitPrice()>100000000000L)
      throw new IllegalArgumentException("Precio unitario base inválido");
    long price=input.baseUnitPrice(); int qty=input.quantity();
    BigDecimal r=rate(input.commissionRate());
    long c=rounded(BigDecimal.valueOf(price).multiply(r));
    long sale=Math.addExact(price,c);
    return new Item(input.description().trim(),qty,price,r,c,sale,Math.multiplyExact(price,qty),Math.multiplyExact(c,qty),Math.multiplyExact(sale,qty));
  }
  public static Totals totals(List<Item> items, BigDecimal vatRate, BigDecimal advanceRate) {
    long base=0,c=0,sub=0;
    for(Item i:items){base=Math.addExact(base,i.baseTotal());c=Math.addExact(c,i.commissionTotal());sub=Math.addExact(sub,i.saleTotal());}
    if(sub>900000000000000L) throw new IllegalArgumentException("Subtotal excede el límite permitido");
    long vat=rounded(BigDecimal.valueOf(sub).multiply(vatRate));
    long total=Math.addExact(sub,vat);
    long advance=rounded(BigDecimal.valueOf(total).multiply(advanceRate));
    return new Totals(base,c,sub,vat,total,advance,total-advance);
  }
}
