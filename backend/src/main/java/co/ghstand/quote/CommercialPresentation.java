package co.ghstand.quote;

import java.math.*;
import java.util.*;
import java.text.NumberFormat;
import static co.ghstand.quote.Models.*;

/** La moneda de presentación no modifica el registro contable interno en COP. */
final class CommercialPresentation {
    record Row(int quantity, String description, long unit, long total) {}
    record Document(Presentation options, List<Row> rows, List<String> components,
                    long subtotal, long vat, long total, long advance, long balance) {
        String money(long amount) {
            if ("USD".equals(options.currency())) {
                var format=NumberFormat.getNumberInstance(Locale.US);
                format.setMinimumFractionDigits(2);format.setMaximumFractionDigits(2);
                return "USD "+format.format(BigDecimal.valueOf(amount,2));
            }
            return "$"+NumberFormat.getIntegerInstance(Locale.forLanguageTag("es-CO")).format(amount);
        }
    }
    static Presentation normalize(Presentation value) {
        if(value==null) return new Presentation("COP","",false,"");
        String currency=value.currency()==null?"COP":value.currency().trim().toUpperCase(Locale.ROOT);
        if(!currency.equals("COP")&&!currency.equals("USD"))throw new IllegalArgumentException("Moneda: COP o USD.");
        String rate="";
        if(currency.equals("USD")){
            String raw=value.exchangeRate()==null?"":value.exchangeRate().trim().replace(',','.');
            if(!raw.matches("[0-9]{1,7}(\\.[0-9]{1,4})?")) throw new IllegalArgumentException("Indica la tasa de cambio en COP por 1 USD, sin separadores de miles.");
            var n=new BigDecimal(raw);
            if(n.compareTo(BigDecimal.ONE)<0||n.compareTo(BigDecimal.valueOf(1000000L))>0)
                throw new IllegalArgumentException("Tasa de cambio inválida (1 a 1.000.000 COP por USD).");
            rate=n.stripTrailingZeros().toPlainString();
        }
        String title=value.unifiedTitle()==null?"":value.unifiedTitle().trim();
        if(title.length()>500)throw new IllegalArgumentException("Título unificado: máximo 500 caracteres.");
        if(value.unified()&&title.isBlank())title="Servicio integral";
        return new Presentation(currency,rate,value.unified(),title);
    }
    static String component(Item i){
        return (i.quantity()==1?"":i.quantity()+" × ")+i.description();
    }
    static Document calculate(List<Item> items, BigDecimal vatRate, BigDecimal advanceRate, Presentation input){
        Presentation p=normalize(input);
        boolean usd="USD".equals(p.currency());
        BigDecimal rate=usd?new BigDecimal(p.exchangeRate()):BigDecimal.ONE;
        List<Row> rows=new ArrayList<>();
        List<String> components=new ArrayList<>();
        long subtotal=0;
        for(Item i:items){
            // Redondeo por unidad a la precisión de la moneda publicada, conservando los totales coherentes.
            long unit=usd?BigDecimal.valueOf(i.saleUnitPrice()).movePointRight(2).divide(rate,0,RoundingMode.HALF_UP).longValueExact():i.saleUnitPrice();
            long total=Math.multiplyExact(unit,i.quantity());
            subtotal=Math.addExact(subtotal,total);
            rows.add(new Row(i.quantity(),i.description(),unit,total));
            if(p.unified())components.add(component(i));
        }
        if(p.unified())rows=List.of(new Row(1,p.unifiedTitle(),subtotal,subtotal));
        long vat=QuoteCalculator.rounded(BigDecimal.valueOf(subtotal).multiply(vatRate));
        long total=Math.addExact(subtotal,vat);
        long advance=QuoteCalculator.rounded(BigDecimal.valueOf(total).multiply(advanceRate));
        return new Document(p,List.copyOf(rows),List.copyOf(components),subtotal,vat,total,advance,total-advance);
    }
}
