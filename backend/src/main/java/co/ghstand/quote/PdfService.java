package co.ghstand.quote;

import com.openhtmltopdf.pdfboxout.PdfRendererBuilder;
import java.io.*;
import java.time.*;
import java.time.format.DateTimeFormatter;
import java.util.*;
import org.springframework.stereotype.Service;
import static co.ghstand.quote.Models.*;

@Service
class PdfService {
  static String escape(String x){return x==null?"":x.replace("&","&amp;").replace("<","&lt;").replace(">","&gt;").replace("\"","&quot;").replace("'","&#39;").replace("\n","<br/>");}
  private static String logo(){
    try(var in=PdfService.class.getResourceAsStream("/branding/gh-logo.png")){
      if(in==null)return "";
      return "data:image/png;base64,"+Base64.getEncoder().encodeToString(in.readAllBytes());
    }catch(IOException e){throw new IllegalStateException("No fue posible cargar el logotipo",e);}
  }
  private static boolean present(String s){return s!=null&&!s.isBlank();}
  private static String percent(java.math.BigDecimal n){return n.movePointRight(2).stripTrailingZeros().toPlainString()+"%";}
  /** Split only for layout, never truncate content or repeat a commercial amount. */
  static List<String> chunks(String text){
    if(text==null||text.isEmpty())return List.of("");
    List<String> result=new ArrayList<>();
    int start=0;
    while(start<text.length()){
      int end=Math.min(start+620,text.length());
      // A document with many manual line breaks must not create a row taller than the page.
      int lines=0;
      for(int j=start;j<end;j++)if(text.charAt(j)=='\n'&&++lines>=11){end=j+1;break;}
      if(end<text.length() && text.charAt(end-1)!='\n'){
        int split=end;
        while(split>start&&!Character.isWhitespace(text.charAt(split-1)))split--;
        if(split>start)end=split;
      }
      if(end<text.length()&&Character.isHighSurrogate(text.charAt(end-1)))end--;
      if(end<=start)end=Math.min(start+1,text.length());
      result.add(text.substring(start,end));start=end;
    }
    return result;
  }
  byte[] create(Quote q) {
    if(q.status()==Status.DRAFT||q.number()==null||q.company()==null)throw new IllegalArgumentException("Emite la cotización antes de descargar");
    var c=q.company(); var t=CommercialPresentation.calculate(q.items(),q.vatRate(),q.advanceRate(),q.presentation());
    String currency=t.options().currency();
    StringBuilder b=new StringBuilder("""
      <html xmlns="http://www.w3.org/1999/xhtml"><head><meta charset="UTF-8"/><style>
      @page {size:Letter;margin:18mm 15mm 17mm;
        @top-left {content:"GH STAND  /  PROPUESTA COMERCIAL";font:8pt sans-serif;color:#69635d;}
        @top-right {content:"COT-""").append(q.number()).append("""
      ";font:8pt sans-serif;color:#69635d;}
        @bottom-left {content:"www.ghstand.com.co";font:8pt sans-serif;color:#6c6863;}
        @bottom-right {content:"Página " counter(page) " de " counter(pages);font:8pt sans-serif;color:#6c6863;}
      }
      @page :first {@top-left {content:normal;} @top-right {content:normal;}}
      body {margin:0;color:#201d1e;font:10pt sans-serif;line-height:1.42;}
      h1,h2,h3,p {margin:0;} h2 {font-size:13pt;margin:14pt 0 7pt;page-break-after:avoid;}
      .muted {color:#69635d;font-size:9pt;} .label {color:#69635d;font-size:8pt;font-weight:bold;letter-spacing:.4pt;text-transform:uppercase;}
      table {border-collapse:collapse;width:100%;table-layout:fixed;}
      .mast {border-bottom:3pt solid #fec22b;margin-bottom:13pt;} .mast td {vertical-align:middle;padding:0 0 12pt;}
      .logo {width:174pt;height:auto;} .mast-title {text-align:right;} .mast-title h1 {font-size:24pt;letter-spacing:-.7pt;line-height:1.12;margin:3pt 0 5pt;}
      .doc-number {font-size:15pt;font-weight:bold;}
      .info {background:#f7f6f3;margin-bottom:12pt;border:1pt solid #e8e5dd;}
      .info td {width:50%;vertical-align:top;padding:10pt 12pt;}
      .info td+td {border-left:1pt solid #e8e5dd;}
      .info strong {font-size:11pt;} .info p {margin:3pt 0;word-wrap:break-word;}
      .intro {margin:0 0 11pt;word-wrap:break-word;}
      .section-banner {font-size:12pt;font-weight:bold;margin:12pt 0 7pt;page-break-after:avoid;}
      .section-banner .currency {font-size:8pt;color:#69635d;font-weight:normal;}
      .items {-fs-table-paginate:paginate;}
      .items thead {display:table-header-group;}
      .items th {background:#201d1e;color:#fff;padding:8pt 5pt;font-size:8pt;text-align:left;font-weight:bold;}
      .items td {padding:6pt 5pt;vertical-align:top;border-bottom:.6pt solid #e8e5dd;word-wrap:break-word;}
      .items tr {page-break-inside:avoid;}
      .items .qty {text-align:center;}
      .items .number {text-align:right;font-size:9pt;word-wrap:break-word;}
      .items .desc {line-height:1.38;}
      .items tr.alt td {background:#faf9f6;}
      .items tr.cont td {border-bottom:0;padding-top:2pt;}
      .continued {display:block;font-size:8pt;color:#716b63;}
      .bundle {margin:10pt 0 12pt;}
      .bundle-item {padding:0 0 7pt 12pt;margin:0 0 0 7pt;border-left:1pt solid #e5bb54;word-wrap:break-word;page-break-inside:avoid;}
      .summary {margin:14pt 0 7pt;page-break-inside:avoid;}
      .summary>tbody>tr>td {vertical-align:top;}
      .summary-left {width:48%;padding-right:13pt;} .summary-right {width:52%;}
      .payment {border:1pt solid #e8e5dd;} .payment td {padding:8pt 9pt;border-bottom:1pt solid #e8e5dd;}
      .price td {padding:7pt 9pt;border-bottom:1pt solid #e8e5dd;}
      .price .amount,.payment .amount{text-align:right;font-weight:bold;word-wrap:break-word;}
      .price .grand td {background:#fec22b;border:0;color:#201d1e;font-size:12pt;font-weight:bold;padding:10pt 9pt;}
      .terms {font-size:9pt;line-height:1.48;word-wrap:break-word;}
      .terms p {margin:0 0 5pt;}
      .contact {border-top:1pt solid #fec22b;margin:14pt 0 0;padding:8pt 0 0;font-size:8.5pt;color:#69635d;word-wrap:break-word;page-break-inside:avoid;}
      </style></head><body>
      """);
    String image=logo();
    b.append("<table class='mast'><tr><td>");
    if(present(image))b.append("<img class='logo' src='").append(image).append("' alt='GH STAND'/>");
    else b.append("<strong>").append(escape(c.companyName())).append("</strong>");
    b.append("</td><td class='mast-title'><span class='label'>Propuesta comercial</span><h1>Cotización</h1><span class='doc-number'>COT-").append(q.number()).append("</span><br/><span class='muted'>");
    b.append((q.issuedAt()==null?q.createdAt():q.issuedAt()).atZone(ZoneId.of("America/Bogota")).toLocalDate().format(DateTimeFormatter.ofPattern("dd/MM/yyyy")));
    b.append(" &#160; | &#160; Vigencia: ").append(q.validityDays()).append(" días</span></td></tr></table>");
    b.append("<table class='info'><tr><td><span class='label'>Preparado para</span><p><strong>").append(escape(q.client().name())).append("</strong></p>");
    if(present(q.client().taxId()))b.append("<p>Identificación: ").append(escape(q.client().taxId())).append("</p>");
    if(present(q.client().email()))b.append("<p>").append(escape(q.client().email())).append("</p>");
    if(present(q.client().phone()))b.append("<p>").append(escape(q.client().phone())).append("</p>");
    b.append("</td><td><span class='label'>Proyecto / evento</span><p><strong>").append(escape(q.event().name())).append("</strong></p>");
    if(present(q.event().venue())||present(q.event().city()))b.append("<p>").append(escape(q.event().venue())).append(present(q.event().venue())&&present(q.event().city())?" · ":"").append(escape(q.event().city())).append("</p>");
    b.append("<p>Fecha: ").append(q.event().date()==null?"Por confirmar":q.event().date().format(DateTimeFormatter.ofPattern("dd/MM/yyyy"))).append("</p></td></tr></table>");
    if(present(q.introduction()))b.append("<p class='intro'>").append(escape(q.introduction())).append("</p>");
    b.append("<div class='section-banner'>Alcance de la propuesta <span class='currency'> | ").append(currency.equals("USD")?"USD · dólares estadounidenses":"COP · pesos colombianos").append("</span></div>");
    b.append("<table class='items'><colgroup><col width='7%'/><col width='57%'/><col width='18%'/><col width='18%'/></colgroup><thead><tr><th class='qty'>Cant.</th><th>Descripción</th><th class='number'>Vr. unitario</th><th class='number'>Vr. total</th></tr></thead><tbody>");
    int index=0;
    for(var i:t.rows()){
      List<String> pieces=chunks(i.description());boolean first=true;
      for(String piece:pieces){
        b.append("<tr class='").append(index%2==1?"alt ":"").append(first?"":"cont").append("'><td class='qty'>").append(first?String.valueOf(i.quantity()):"").append("</td><td class='desc'>");
        if(!first)b.append("<span class='continued'>Continuación</span>");
        if(t.options().unified()&&first)b.append("<strong>").append(escape(piece)).append("</strong>");else b.append(escape(piece));
        b.append("</td><td class='number'>").append(first?t.money(i.unit()):"").append("</td><td class='number'>").append(first?t.money(i.total()):"").append("</td></tr>");
        first=false;
      }
      index++;
    }
    b.append("</tbody></table>");
    if(t.options().unified()){
      b.append("<div class='bundle'><div class='section-banner'>Elementos incluidos</div>");
      for(String detail:t.components()){
        boolean first=true;
        for(String piece:chunks(detail)){b.append("<div class='bundle-item'>").append(first?"&#8226; ":"").append(escape(piece)).append("</div>");first=false;}
      }
      b.append("</div>");
    }
    b.append("<table class='summary'><tbody><tr><td class='summary-left'><div class='label' style='margin-bottom:7pt'>Forma de pago</div><table class='payment'><colgroup><col width='48%'/><col width='52%'/></colgroup><tr><td>Anticipo<br/><span class='muted'>").append(percent(q.advanceRate())).append("</span></td><td class='amount'>").append(t.money(t.advance())).append("</td></tr><tr><td>Saldo<br/><span class='muted'>").append(percent(java.math.BigDecimal.ONE.subtract(q.advanceRate()))).append("</span></td><td class='amount'>").append(t.money(t.balance())).append("</td></tr></table></td><td class='summary-right'><div class='label' style='margin-bottom:7pt'>Resumen económico</div><table class='price'><colgroup><col width='40%'/><col width='60%'/></colgroup>");
    b.append(row("Subtotal",t.money(t.subtotal()),false)).append(row("IVA "+percent(q.vatRate()),t.money(t.vat()),false)).append(row("TOTAL",t.money(t.total()),true)).append("</table></td></tr></tbody></table>");
    if(present(q.terms())){b.append("<h2>Condiciones comerciales</h2><div class='terms'>");
      for(String line:q.terms().split("\\R",-1)){if(line.isBlank())b.append("<p>&#160;</p>");else b.append("<p>").append(escape(line)).append("</p>");}b.append("</div>");}
    b.append("<div class='contact'><strong>").append(escape(c.companyName())).append("</strong>");
    if(present(c.companyTaxId()))b.append(" · NIT / ID: ").append(escape(c.companyTaxId()));
    if(present(c.email()))b.append(" · ").append(escape(c.email()));
    if(present(c.phone()))b.append(" · ").append(escape(c.phone()));
    if(present(c.address()))b.append("<br/>").append(escape(c.address()));
    b.append("</div></body></html>");
    try(ByteArrayOutputStream out=new ByteArrayOutputStream()){
      new PdfRendererBuilder().withHtmlContent(b.toString(),null).toStream(out).run();return out.toByteArray();
    }catch(Exception e){throw new IllegalStateException("No fue posible generar el PDF",e);}
  }
  static String row(String label,String val,boolean high){return "<tr"+(high?" class='grand'":"")+"><td>"+label+"</td><td class='amount'>"+val+"</td></tr>";}
}
