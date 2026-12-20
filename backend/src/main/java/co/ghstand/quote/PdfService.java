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
  byte[] create(Quote q) {return create(q,List.of());}
  byte[] create(Quote q,List<QuoteRender> renders) {
    if(q.status()==Status.DRAFT||q.number()==null||q.company()==null)throw new IllegalArgumentException("Emite la cotización antes de descargar");
    return render(q,renders,false);
  }
  byte[] preview(Quote q, Settings settings,List<QuoteRender> renders){
    if(q.status()!=Status.DRAFT)throw new IllegalArgumentException("Abre el PDF emitido desde el historial");
    var snapshot=new CompanySnapshot(settings.companyName(),settings.companyTaxId(),settings.email(),settings.phone(),settings.address());
    var sample=new Quote(q.id(),null,q.client(),q.event(),q.introduction(),q.items(),q.salesperson(),q.vatRate(),q.advanceRate(),q.validityDays(),q.terms(),q.totals(),Status.DRAFT,q.commissionStatus(),q.createdBy(),q.updatedBy(),q.createdAt(),q.updatedAt(),Instant.now(),q.audit(),snapshot,q.presentation(),q.revision());
    return render(sample,renders,true);
  }
  private byte[] render(Quote q,List<QuoteRender> renders,boolean draft){
    var c=q.company(); var t=CommercialPresentation.calculate(q.items(),q.vatRate(),q.advanceRate(),q.presentation());
    boolean en=q.event().english();
    String currency=t.options().currency();
    StringBuilder b=new StringBuilder("""
      <html xmlns="http://www.w3.org/1999/xhtml"><head><meta charset="UTF-8"/><style>
      @page {size:Legal;margin:17mm 15mm 18mm;
        @top-left {content:"GH STAND  /  COTIZACIÓN";font:8pt sans-serif;color:#6c6863;}
        @top-right {content:"N.º """ ).append(draft?"BORRADOR":q.number()).append("""
      ";font:8pt sans-serif;color:#6c6863;}
        @bottom-left {content:"www.ghstand.com.co";font:8pt sans-serif;color:#6c6863;}
        @bottom-right {content:"Página " counter(page) " de " counter(pages);font:8pt sans-serif;color:#6c6863;}
      }
      @page :first {@top-left {content:normal;} @top-right {content:normal;}}
      body {margin:0;color:#201d1e;font:9.4pt sans-serif;line-height:1.35;}
      h1,h2,h3,p {margin:0;} h2 {font-size:10.4pt;margin:13pt 0 7pt;page-break-after:avoid;}
      .muted {color:#69635d;font-size:8.5pt;} .label {color:#8b6300;font-weight:bold;}
      table {border-collapse:collapse;width:100%;table-layout:fixed;}
      .mast {border-bottom:1.5pt solid #fec22b;margin-bottom:15pt;} .mast td {vertical-align:middle;padding:0 0 10pt;}
      .logo {width:177pt;height:auto;} .mast-title {text-align:right;} 
      .slogan {font-size:12pt;font-weight:bold;letter-spacing:.35pt;}
      .info {margin-bottom:10pt;} .info>tbody>tr>td {vertical-align:top;}
      .buyer {width:52%;padding-right:12pt;} .buyer strong {font-size:12pt;} .buyer p {margin:2pt 0;word-wrap:break-word;}
      .meta td {padding:1.5pt 0;vertical-align:top;word-wrap:break-word;}
      .meta .value {text-align:right;color:#201d1e;}
     
      .intro {margin:3pt 0 6pt;word-wrap:break-word;}
      .event {margin:0 0 8pt;word-wrap:break-word;} .event p {margin:2pt 0;}
      .currency {color:#69635d;font-size:8pt;text-align:right;margin:0 0 3pt;}
      .items {-fs-table-paginate:paginate;}
      .items thead {display:table-header-group;}
      .items th {background:#fec22b;color:#201d1e;padding:5pt 4pt;font-size:8.6pt;text-align:center;font-weight:bold;border:.7pt solid #ad9250;}
      .items td {padding:4pt 5pt;vertical-align:top;border:.6pt solid #c6c3bb;word-wrap:break-word;}
      .items tr {page-break-inside:avoid;}
      .items .qty {text-align:center;}
      .items td.number {text-align:right;font-size:9pt;word-wrap:break-word;}
      .items .desc {line-height:1.32;}
      .items tr.alt td {background:#fbfaf7;}
      .items tr.cont td {border-top:0;padding-top:3pt;}
      .continued {display:block;font-size:7.8pt;color:#716b63;}
      .items tr.bundle-part td {border-top:0;border-bottom:0;}
      .items tr.bundle-part.last td {border-bottom:.6pt solid #c6c3bb;}
      .summary {margin:0 0 9pt;page-break-inside:avoid;}
      .summary>tbody>tr>td {vertical-align:top;}
      .summary-left {width:68%;padding:8pt 0 0;} .summary-right {width:32%;}
      .payment {font-size:9.4pt;line-height:1.4;}
      .price td {padding:4pt 7pt;text-align:right;font-weight:bold;font-size:9pt;}
      .price .amount {background:#fff0b9;text-align:right;word-wrap:break-word;}
      .price .grand td {font-weight:bold;font-size:10.5pt;border-top:.7pt solid #d6ae3e;}
      .price .grand .amount {background:#fec22b;}
      .terms {font-size:9.1pt;line-height:1.38;word-wrap:break-word;}
      .terms p {margin:0 0 4pt;}
      .terms-block {margin-top:6pt;} .keep-terms {page-break-inside:avoid;}
      .contact {border-top:2pt solid #fec22b;margin:13pt 0 0;padding:7pt 0 0;font-size:8.5pt;word-wrap:break-word;page-break-inside:avoid;}
      .contact .thanks {font-size:10pt;color:#8b6300;font-weight:bold;margin:0 0 5pt;}
      .contact-band {background:#fec22b;padding:7pt 9pt;color:#201d1e;}
      .contact-band p {margin:2pt 0;}
      .render-page {page-break-before:always;text-align:center;} .render-page img {margin-top:18pt;}
      </style></head><body>
      """);
    if(en){
      String css=b.toString().replace("COTIZACIÓN","QUOTATION").replace("N.º","No.").replace("BORRADOR","DRAFT").replace("Página ","Page ").replace(" de "," of ");
      b.setLength(0);b.append(css);
    }
    if(draft)b.append((en?"<p style='background:#fff0b9;text-align:center;font-weight:bold;padding:5pt;margin-bottom:8pt'>DRAFT · NOT ISSUED</p>":"<p style='background:#fff0b9;text-align:center;font-weight:bold;padding:5pt;margin-bottom:8pt'>BORRADOR · PENDIENTE DE EMISIÓN</p>"));
    String image=logo();
    b.append("<table class='mast'><tr><td>");
    if(present(image))b.append("<img class='logo' src='").append(image).append("' alt='GH STAND'/>");
    else b.append("<strong>").append(escape(c.companyName())).append("</strong>");
    b.append((en?"</td><td class='mast-title'><span class='slogan'>SOLUTIONS THAT MAKE AN IMPACT!</span></td></tr></table>":"</td><td class='mast-title'><span class='slogan'>¡SOLUCIONES QUE IMPACTAN!</span></td></tr></table>"));
    b.append((en?"<table class='info'><tbody><tr><td class='buyer'><span class='label'>Prepared for</span><p><strong>":"<table class='info'><tbody><tr><td class='buyer'><span class='label'>Presupuesto para</span><p><strong>")).append(escape(q.client().name())).append("</strong></p>");
    if(present(q.client().taxId()))b.append((en?"<p>Tax ID: ":"<p>NIT / ID: ")).append(escape(q.client().taxId())).append("</p>");
    if(present(q.client().phone()))b.append("<p>").append(escape(q.client().phone())).append("</p>");
    b.append("</td><td><table class='meta'><colgroup><col width='53%'/><col width='47%'/></colgroup>");
    String date=(q.issuedAt()==null?q.createdAt():q.issuedAt()).atZone(ZoneId.of("America/Bogota")).toLocalDate().format(DateTimeFormatter.ofPattern("dd/MM/yyyy"));
    b.append(meta((en?"Date:":"Fecha:"),date)).append(meta((en?"Quote #:":"Cotización #:"),draft?(en?"DRAFT":"BORRADOR"):String.valueOf(q.number())));
    if(q.revision()!=null && !(q.number() instanceof String))b.append(meta((en?"Revision of:":"Revisión de:"),"COT-"+q.revision().parentNumber()));
    if(present(q.client().email()))b.append(meta((en?"Email:":"Correo:"),q.client().email()));
    b.append(meta((en?"Valid for:":"Validez de la cotización:"),q.validityDays()+(en?" days":" días"))).append("</table></td></tr></tbody></table>");
    if(present(q.introduction()))b.append("<p class='intro'>").append(escape(q.introduction())).append("</p>");
    b.append("<div class='event'>");
    b.append((en?"<p><span class='label'>Event date: </span>":"<p><span class='label'>Fecha del evento: </span>")).append(q.event().date()==null?(en?"To be confirmed":"Por confirmar"):q.event().date().format(DateTimeFormatter.ofPattern("dd/MM/yyyy"))).append("</p>");
    if(q.event().setupDate()!=null)b.append(en?"<p><span class='label'>Setup date: </span>":"<p><span class='label'>Fecha de montaje: </span>").append(q.event().setupDate().format(DateTimeFormatter.ofPattern("dd/MM/yyyy"))).append("</p>");
    if(present(q.event().venue())||present(q.event().city())){
      b.append("<p>");
    if(present(q.event().venue()))b.append((en?"<span class='label'>Venue: </span>":"<span class='label'>Lugar: </span>")).append(escape(q.event().venue()));
    if(present(q.event().venue())&&present(q.event().city()))b.append(" &#160; / &#160; ");
      if(present(q.event().city()))b.append((en?"<span class='label'>City: </span>":"<span class='label'>Ciudad: </span>")).append(escape(q.event().city()));
      b.append("</p>");
    }
    if(present(q.event().name()))b.append((en?"<p><span class='label'>Event: </span>":"<p><span class='label'>Evento: </span>")).append(escape(q.event().name())).append("</p>");
    b.append((en?"</div><div class='currency'>Currency: ":"</div><div class='currency'>Moneda: ")).append(currency.equals("USD")?(en?"USD · US dollars":"USD · Dólares estadounidenses"):(en?"COP · Colombian pesos":"COP · Pesos colombianos")).append("</div>");
    b.append((en?"<table class='items'><colgroup><col width='8%'/><col width='60%'/><col width='16%'/><col width='16%'/></colgroup><thead><tr><th>QTY</th><th>DESCRIPTION</th><th>UNIT PRICE</th><th>AMOUNT</th></tr></thead><tbody>":"<table class='items'><colgroup><col width='8%'/><col width='60%'/><col width='16%'/><col width='16%'/></colgroup><thead><tr><th>CANT.</th><th>DESCRIPCIÓN</th><th>Vr. UNITARIO</th><th>Vr. TOTAL</th></tr></thead><tbody>"));
    int index=0;
    for(var i:t.rows()){
      List<String> pieces=chunks(i.description());boolean first=true;
      for(String piece:pieces){
        b.append("<tr class='").append(index%2==1?"alt ":"").append(t.options().unified()?"bundle-part ":"").append(first?"":"cont").append("'><td class='qty'>").append(first?String.valueOf(i.quantity()):"").append("</td><td class='desc'>");
        if(!first)b.append((en?"<span class='continued'>Continued</span>":"<span class='continued'>Continuación</span>"));
        if(t.options().unified()&&first)b.append("<strong>").append(escape(piece)).append("</strong>");else b.append(escape(piece));
        b.append("</td><td class='number'>").append(first?t.money(i.unit()):"").append("</td><td class='number'>").append(first?t.money(i.total()):"").append("</td></tr>");
        first=false;
      }
      index++;
    }
    if(t.options().unified()){
      // Preserve one commercial item: details are continuation rows in its description column.
      for(int n=0;n<t.components().size();n++){
        List<String> parts=chunks(t.components().get(n));
        for(int j=0;j<parts.size();j++){
          boolean last=n==t.components().size()-1&&j==parts.size()-1;
          b.append("<tr class='bundle-part cont").append(last?" last":"").append("'><td></td><td class='desc'>").append(j==0?"&#8226; ":"").append(escape(parts.get(j))).append("</td><td></td><td></td></tr>");
        }
      }
    }
    b.append("</tbody></table>");
    b.append((en?"<table class='summary'><tbody><tr><td class='summary-left'><p class='payment'><span class='label'>Payment terms: </span>":"<table class='summary'><tbody><tr><td class='summary-left'><p class='payment'><span class='label'>Forma de pago: </span>")).append(percent(q.advanceRate())).append((en?" advance payment and balance due upon delivery.</p></td><td class='summary-right'><table class='price'><colgroup><col width='50%'/><col width='50%'/></colgroup>":" anticipo y saldo contra entrega.</p></td><td class='summary-right'><table class='price'><colgroup><col width='50%'/><col width='50%'/></colgroup>"));
    b.append(row("SUBTOTAL",t.money(t.subtotal()),false)).append(row((en?"VAT ":"IVA ")+percent(q.vatRate()),t.money(t.vat()),false)).append(row("TOTAL",t.money(t.total()),true)).append("</table></td></tr></tbody></table>");
    if(present(q.terms())){b.append("<div class='terms-block").append(q.terms().length()<=1800?" keep-terms":"").append((en?"'><h2>General terms and conditions</h2><div class='terms'>":"'><h2>Condiciones comerciales · Términos generales del servicio</h2><div class='terms'>"));
      for(String line:q.terms().split("\\R",-1)){if(line.isBlank())b.append("<p>&#160;</p>");else b.append("<p>").append(escape(line)).append("</p>");}b.append("</div></div>");}
    b.append((en?"<div class='contact'><p class='thanks'>Thank you for your business</p><div class='contact-band'><p><strong>":"<div class='contact'><p class='thanks'>Gracias por hacer negocios con nosotros</p><div class='contact-band'><p><strong>")).append(escape(c.companyName())).append("</strong>");
    if(present(c.companyTaxId()))b.append((en?" · Tax ID: ":" · NIT / ID: ")).append(escape(c.companyTaxId()));
    if(present(c.address()))b.append(" · ").append(escape(c.address()));
    b.append("</p><p>www.ghstand.com.co");
    if(present(c.email()))b.append(" · ").append(escape(c.email()));
    if(present(c.phone()))b.append(" · ").append(escape(c.phone()));
    b.append("</p></div>");
    b.append("</div>");
    for(var render:renders){
      double scale=Math.min(515.0/render.width(),760.0/render.height());
      int width=Math.max(1,(int)(render.width()*scale)),height=Math.max(1,(int)(render.height()*scale));
      b.append((en?"<div class='render-page'><h2>Visual appendix</h2><p>":"<div class='render-page'><h2>Anexo visual</h2><p>")).append(escape(render.title())).append("</p><img alt='Render del proyecto' style='width:").append(width).append("pt;height:").append(height).append("pt' src='data:image/jpeg;base64,").append(Base64.getEncoder().encodeToString(render.jpeg())).append("'/></div>");
    }
    b.append("</body></html>");
    try(ByteArrayOutputStream out=new ByteArrayOutputStream()){
      new PdfRendererBuilder().withHtmlContent(b.toString(),null).toStream(out).run();return out.toByteArray();
    }catch(Exception e){throw new IllegalStateException("No fue posible generar el PDF",e);}
  }
  static String meta(String label,String val){return "<tr><td class='label'>"+label+"</td><td class='value'>"+escape(val)+"</td></tr>";}
  static String row(String label,String val,boolean high){return "<tr"+(high?" class='grand'":"")+"><td>"+label+"</td><td class='amount'>"+val+"</td></tr>";}
}
