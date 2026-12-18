package co.ghstand.quote;
import com.openhtmltopdf.pdfboxout.PdfRendererBuilder;
import java.io.*;
import java.time.*;
import java.time.format.DateTimeFormatter;
import java.text.NumberFormat;
import java.util.Locale;
import org.springframework.stereotype.Service;
import static co.ghstand.quote.Models.*;

@Service
class PdfService {
  static String escape(String x){return x==null?"":x.replace("&","&amp;").replace("<","&lt;").replace(">","&gt;").replace("\"","&quot;").replace("'","&#39;").replace("\n","<br/>");}
  static String money(long n){return "$"+NumberFormat.getIntegerInstance(Locale.forLanguageTag("es-CO")).format(n);}
  byte[] create(Quote q) {
    if(q.status()==Status.DRAFT||q.number()==null||q.company()==null)throw new IllegalArgumentException("Emite la cotización antes de descargar");
    var c=q.company(); var t=q.totals();
    StringBuilder b=new StringBuilder("""
    <html xmlns="http://www.w3.org/1999/xhtml"><head><meta charset="UTF-8"/><style>
    @page {size: Letter; margin: 19mm 15mm 18mm; @bottom-center {content: "Página " counter(page) " de " counter(pages);font-size:8pt;color:#697383;}}
    body {font:10pt sans-serif;color:#1e293b;} h1 {font-size:24pt;color:#17344b;margin:0;} h2{font-size:14pt;margin:10px 0;}
    .muted {color:#64748b;font-size:9pt;} table {border-collapse:collapse;width:100%;} thead {display:table-header-group;}
    th {background:#17344b;color:white;text-align:left;padding:8px;font-size:9pt;} td{padding:8px 5px;border-bottom:1px solid #dce2e7;vertical-align:top;}
    .num{text-align:right;white-space:nowrap;} .desc{width:56%;word-wrap:break-word;} .total{width:48%;margin-left:52%;page-break-inside:avoid;}
    .highlight {background:#e8eff3;font-weight:bold;} .header{padding-bottom:12pt;border-bottom:3pt solid #34897e;}
    .section {margin:14pt 0 7pt;} .terms{font-size:9pt;} </style></head><body>
    """);
    b.append("<div class='header'><h1>").append(escape(c.companyName())).append("</h1><div class='muted'>").append(escape(c.companyTaxId())).append(" ").append(escape(c.email())).append(" ").append(escape(c.phone())).append("</div></div>");
    b.append("<h2>COTIZACIÓN Nº ").append(q.number()).append("</h2><div>Fecha: ").append((q.issuedAt()==null?q.createdAt():q.issuedAt()).atZone(ZoneId.of("America/Bogota")).toLocalDate().format(DateTimeFormatter.ISO_LOCAL_DATE)).append(" · Vigencia: ").append(q.validityDays()).append(" días</div>");
    b.append("<p><b>Cliente:</b> ").append(escape(q.client().name())).append("<br/><b>Identificación:</b> ").append(escape(q.client().taxId())).append("<br/>").append(escape(q.client().email())).append("</p>");
    b.append("<p><b>Proyecto:</b> ").append(escape(q.event().name())).append("<br/><b>Lugar:</b> ").append(escape(q.event().venue())).append(" / ").append(escape(q.event().city())).append("<br/><b>Fecha del evento:</b> ").append(q.event().date()==null?"Por confirmar":q.event().date()).append("</p><p>").append(escape(q.introduction())).append("</p>");
    b.append("<table><thead><tr><th>Cant.</th><th>Descripción</th><th class='num'>Vr. unitario</th><th class='num'>Total</th></tr></thead><tbody>");
    for(Item i:q.items())b.append("<tr><td>").append(i.quantity()).append("</td><td class='desc'>").append(escape(i.description())).append("</td><td class='num'>").append(money(i.saleUnitPrice())).append("</td><td class='num'>").append(money(i.saleTotal())).append("</td></tr>");
    b.append("</tbody></table><table class='total'>");
    b.append(row("Subtotal",t.subtotal(),false)).append(row("IVA "+q.vatRate().movePointRight(2).stripTrailingZeros().toPlainString()+"%",t.vat(),false)).append(row("TOTAL",t.total(),true)).append(row("Anticipo",t.advance(),false)).append(row("Saldo",t.balance(),false)).append("</table>");
    b.append("<h2 class='section'>Condiciones comerciales</h2><div class='terms'>").append(escape(q.terms())).append("</div><p class='muted'>").append(escape(c.address())).append("</p></body></html>");
    try(ByteArrayOutputStream out=new ByteArrayOutputStream()){new PdfRendererBuilder().withHtmlContent(b.toString(),null).toStream(out).run();return out.toByteArray();}
    catch(Exception e){throw new IllegalStateException("No fue posible generar el PDF",e);}
  }
  static String row(String label,long val,boolean high){return "<tr"+(high?" class='highlight'":"")+"><td>"+label+"</td><td class='num'>"+money(val)+"</td></tr>";}
}
