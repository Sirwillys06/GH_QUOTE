package co.ghstand.quote;

import com.openhtmltopdf.pdfboxout.PdfRendererBuilder;
import java.io.*;
import java.math.BigInteger;
import java.nio.charset.StandardCharsets;
import java.text.NumberFormat;
import java.util.*;
import java.util.zip.*;
import static co.ghstand.quote.AnalyticsService.*;

/** Both exports use the exact same calculated report as the dashboard. */
final class AnalyticsExport {
  private AnalyticsExport(){}
  static String xml(String value){
    if(value==null)return "";
    StringBuilder b=new StringBuilder();
    value.codePoints().filter(c->c==9||c==10||c==13||c>=32&&c<=0xD7FF||c>=0xE000&&c<=0xFFFD||c>=0x10000&&c<=0x10FFFF).forEach(b::appendCodePoint);
    return b.toString().replace("&","&amp;").replace("<","&lt;").replace(">","&gt;").replace("\"","&quot;").replace("'","&apos;");
  }
  static String money(String amount){return "$"+NumberFormat.getIntegerInstance(Locale.forLanguageTag("es-CO")).format(new BigInteger(amount));}
  static String state(String s){return switch(s){case "APPROVED"->"Aprobada";case "PENDING"->"Pendiente";case "REJECTED"->"No aprobada";case "PROJECTED"->"Proyectada";case "PAYABLE"->"Por pagar";case "PAID"->"Pagada";case "CANCELLED"->"Cancelada";default->"Sin comisión";};}
  static String commissionLabel(Row row){
    if(new BigInteger(row.commission()).signum()==0)return "Sin comisión";
    if(row.status().equals("REJECTED"))return "Cancelada";
    if(row.status().equals("PENDING"))return "Proyectada";
    if(row.commissionStatus().equals("PAID")||row.commissionStatus().equals("PAYABLE"))return state(row.commissionStatus());
    return "Aprobada sin liquidar";
  }
  private static String sellerLabel(String s){return s==null?"Todos":s.isEmpty()?"GH STAND":s;}
  record Num(String value){}
  static Num n(String value){return new Num(value);}
  static Num n(int value){return n(""+value);}
  record Sheet(String name,List<List<Object>> rows,int headerRow,double[] widths){}
  static List<Object> row(Object... values){return Arrays.asList(values);}
  static List<List<Object>> metrics(Report r){
    var t=r.totals();
    return List.of(row("Oportunidades emitidas",n(t.count())),row("Aprobadas",n(t.approved())),row("Pendientes",n(t.pending())),row("No aprobadas",n(t.rejected())),
      row("Tasa de aprobación sobre emitidas",t.approvalRate()==null?"Sin datos":String.format(Locale.ROOT,"%.1f%%",t.approvalRate())),
      row("Total cotizado antes de IVA",n(t.quoted())),row("Subtotal aprobado",n(t.approvedAmount())),row("Subtotal pendiente",n(t.pendingAmount())),row("Subtotal no aprobado",n(t.rejectedAmount())),
      row("Valor base aprobado",n(t.approvedBase())),row("IVA aprobado",n(t.approvedVat())),row("Total aprobado con IVA",n(t.approvedGross())),row("Ticket promedio aprobado antes de IVA",n(t.averageApproved())),
      row("Comisión proyectada en pendientes",n(t.projected())),row("Comisión aprobada total",n(t.approvedCommission())),row("Comisión aprobada sin liquidar",n(t.approvedProjected())),row("Comisión por pagar",n(t.payable())),row("Comisión pagada",n(t.paid())),row("Comisión cancelada (no aprobadas)",n(t.cancelled())));
  }
  static byte[] xlsx(Report r) {
    List<Sheet> sheets=new ArrayList<>();
    List<List<Object>> summary=new ArrayList<>(List.of(row("GH QUOTE | REPORTE COMERCIAL INTERNO"),row("Desde",r.from(),"Hasta",r.to()),row("Comercial",sellerLabel(r.seller())),row("Generado (UTC)",r.generatedAt()),row(r.rule()),row("Valores aprobados no son efectivo recibido ni utilidad neta."),row("Valores de más de 15 dígitos se guardan como texto para conservar precisión."),row("Indicador","Valor / COP")));
    summary.addAll(metrics(r));sheets.add(new Sheet("Resumen",summary,8,new double[]{62,28,14,20}));
    var months=new ArrayList<List<Object>>();months.add(row("Mes","Oportunidades","Aprobadas","Cotizado COP sin IVA","Aprobado COP sin IVA"));
    for(var m:r.months())months.add(row(m.month(),n(m.count()),n(m.approved()),n(m.quoted()),n(m.approvedAmount())));sheets.add(new Sheet("Evolución",months,1,new double[]{15,18,15,25,25}));
    var clients=new ArrayList<List<Object>>();clients.add(row("Cliente","NIT / ID","Oportunidades","Aprobadas","Cotizado COP sin IVA","Aprobado COP sin IVA"));
    for(var c:r.clients())clients.add(row(c.client(),c.taxId(),n(c.count()),n(c.approved()),n(c.quoted()),n(c.approvedAmount())));sheets.add(new Sheet("Clientes",clients,1,new double[]{48,22,18,15,25,25}));
    var commissions=new ArrayList<List<Object>>();commissions.add(row("Comercial","Oportunidades","Aprobadas","Cotizado COP sin IVA","Aprobado COP sin IVA","Proyectada COP","Aprobada sin liquidar COP","Por pagar COP","Pagada COP","Cancelada COP"));
    for(var s:r.commercial())commissions.add(row(sellerLabel(s.seller()),n(s.count()),n(s.approved()),n(s.quoted()),n(s.approvedAmount()),n(s.projected()),n(s.approvedProjected()),n(s.payable()),n(s.paid()),n(s.cancelled())));sheets.add(new Sheet("Comisiones",commissions,1,new double[]{27,18,15,22,22,22,30,22,22,22}));
    var detail=new ArrayList<List<Object>>();detail.add(row("Cotización","Fecha emisión","Cliente","NIT / ID","Proyecto","Comercial","Estado","Estado comisión","Base COP","Comisión COP","Subtotal COP","IVA COP","Total COP","Revisión"));
    for(var q:r.rows())detail.add(row("COT-"+q.number(),q.issuedDate(),q.client(),q.taxId(),q.project(),sellerLabel(q.seller()),state(q.status()),commissionLabel(q),n(q.base()),n(q.commission()),n(q.subtotal()),n(q.vat()),n(q.total()),q.revision()?"Sí":"No"));sheets.add(new Sheet("Detalle",detail,1,new double[]{18,17,44,20,45,25,18,22,20,20,20,18,20,12}));
    try(var bytes=new ByteArrayOutputStream();var zip=new ZipOutputStream(bytes,StandardCharsets.UTF_8)){
      String ns="http://schemas.openxmlformats.org/spreadsheetml/2006/main";
      String rel="http://schemas.openxmlformats.org/officeDocument/2006/relationships";
      var types=new StringBuilder("<Types xmlns='http://schemas.openxmlformats.org/package/2006/content-types'><Default Extension='rels' ContentType='application/vnd.openxmlformats-package.relationships+xml'/><Default Extension='xml' ContentType='application/xml'/><Override PartName='/xl/workbook.xml' ContentType='application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml'/><Override PartName='/xl/styles.xml' ContentType='application/vnd.openxmlformats-officedocument.spreadsheetml.styles+xml'/>");
      var workbook=new StringBuilder("<workbook xmlns='"+ns+"' xmlns:r='"+rel+"'><sheets>");
      var rels=new StringBuilder("<Relationships xmlns='http://schemas.openxmlformats.org/package/2006/relationships'>");
      for(int i=0;i<sheets.size();i++){int j=i+1;var sheet=sheets.get(i);
        types.append("<Override PartName='/xl/worksheets/sheet").append(j).append(".xml' ContentType='application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml'/>");
        workbook.append("<sheet name='").append(xml(sheet.name())).append("' sheetId='").append(j).append("' r:id='rId").append(j).append("'/>");
        rels.append("<Relationship Id='rId").append(j).append("' Type='").append(rel).append("/worksheet' Target='worksheets/sheet").append(j).append(".xml'/>");
        write(zip,"xl/worksheets/sheet"+j+".xml",sheet(sheet,ns));
      }
      rels.append("<Relationship Id='rIdStyles' Type='").append(rel).append("/styles' Target='styles.xml'/></Relationships>");
      write(zip,"[Content_Types].xml",types.append("</Types>").toString());
      write(zip,"_rels/.rels","<Relationships xmlns='http://schemas.openxmlformats.org/package/2006/relationships'><Relationship Id='rId1' Type='"+rel+"/officeDocument' Target='xl/workbook.xml'/></Relationships>");
      write(zip,"xl/workbook.xml",workbook.append("</sheets></workbook>").toString());
      write(zip,"xl/_rels/workbook.xml.rels",rels.toString());
      write(zip,"xl/styles.xml","""
        <styleSheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main">
        <fonts count="2"><font><sz val="11"/><name val="Calibri"/></font><font><b/><sz val="11"/><name val="Calibri"/></font></fonts>
        <fills count="3"><fill><patternFill patternType="none"/></fill><fill><patternFill patternType="gray125"/></fill><fill><patternFill patternType="solid"><fgColor rgb="FFFEC22B"/><bgColor indexed="64"/></patternFill></fill></fills>
        <borders count="1"><border><left/><right/><top/><bottom/><diagonal/></border></borders>
        <cellStyleXfs count="1"><xf numFmtId="0" fontId="0" fillId="0" borderId="0"/></cellStyleXfs>
        <cellXfs count="4"><xf numFmtId="0" fontId="0" fillId="0" borderId="0" xfId="0"/><xf numFmtId="0" fontId="1" fillId="2" borderId="0" xfId="0" applyFill="1" applyFont="1"/><xf numFmtId="3" fontId="0" fillId="0" borderId="0" xfId="0" applyNumberFormat="1"/><xf numFmtId="0" fontId="0" fillId="0" borderId="0" xfId="0" applyAlignment="1"><alignment wrapText="1" vertical="center"/></xf></cellXfs>
        <cellStyles count="1"><cellStyle name="Normal" xfId="0" builtinId="0"/></cellStyles></styleSheet>
        """);
      zip.finish();return bytes.toByteArray();
    }catch(IOException e){throw new IllegalStateException("No se pudo generar el Excel",e);}
  }
  static String column(int n){StringBuilder b=new StringBuilder();for(;n>0;n=(n-1)/26)b.insert(0,(char)('A'+(n-1)%26));return b.toString();}
  static String sheet(Sheet sh,String ns){
    var b=new StringBuilder("<worksheet xmlns='"+ns+"'><sheetViews><sheetView workbookViewId='0'><pane ySplit='"+sh.headerRow()+"' topLeftCell='A"+(sh.headerRow()+1)+"' activePane='bottomLeft' state='frozen'/></sheetView></sheetViews><cols>");
    for(int i=0;i<sh.widths().length;i++)b.append("<col min='").append(i+1).append("' max='").append(i+1).append("' width='").append(sh.widths()[i]).append("' customWidth='1'/>");
    b.append("</cols><sheetData>");
    for(int i=0;i<sh.rows().size();i++){var row=sh.rows().get(i);int pos=i+1;boolean note=sh.headerRow()==8&&pos>=5&&pos<=7;b.append("<row r='").append(pos).append("'");if(note)b.append(" ht='").append(pos==5?40:25).append("' customHeight='1'");b.append(">");
      for(int j=0;j<row.size();j++){Object val=row.get(j);String ref=column(j+1)+pos;
        if(val instanceof Num num&&num.value().length()<=15)b.append("<c r='").append(ref).append("' s='2'><v>").append(num.value()).append("</v></c>");
        else b.append("<c r='").append(ref).append("' t='inlineStr' s='").append(note?3:pos==sh.headerRow()?1:0).append("'><is><t xml:space='preserve'>").append(xml(val instanceof Num num?num.value():Objects.toString(val,""))).append("</t></is></c>");
      }
      b.append("</row>");
    }
    b.append("</sheetData>");
    if(sh.headerRow()==8)b.append("<mergeCells count='4'><mergeCell ref='A1:D1'/><mergeCell ref='A5:D5'/><mergeCell ref='A6:D6'/><mergeCell ref='A7:D7'/></mergeCells>");
    if(sh.headerRow()==1)b.append("<autoFilter ref='A1:").append(column(sh.widths().length)).append(Math.max(1,sh.rows().size())).append("'/>");
    return b.append("</worksheet>").toString();
  }
  private static void write(ZipOutputStream zip,String path,String content)throws IOException{zip.putNextEntry(new ZipEntry(path));zip.write(("<?xml version='1.0' encoding='UTF-8' standalone='yes'?>"+content.strip()).getBytes(StandardCharsets.UTF_8));zip.closeEntry();}
  static byte[] pdf(Report r){
    var b=new StringBuilder("""
      <html xmlns="http://www.w3.org/1999/xhtml"><head><meta charset="UTF-8"/><style>
      @page{size:A4;margin:16mm 14mm 18mm;@bottom-left{content:"GH QUOTE | Uso interno";font:8pt sans-serif;color:#666;}@bottom-right{content:"Página " counter(page) " de " counter(pages);font:8pt sans-serif;color:#666;}}
      body{font:9pt sans-serif;color:#201d1e;line-height:1.4;} h1{font-size:20pt;margin:8pt 0 4pt;} h2{font-size:12pt;margin:14pt 0 5pt;page-break-after:avoid;} p{margin:4pt 0;} .head{border-bottom:2pt solid #fec22b;padding-bottom:8pt;} .muted{color:#666;font-size:8pt;} .note{background:#fff2cf;padding:7pt;margin:10pt 0;word-wrap:break-word;} table{width:100%;border-collapse:collapse;table-layout:fixed;-fs-table-paginate:paginate;} thead{display:table-header-group;} th{background:#fec22b;text-align:left;} td,th{padding:5pt;border-bottom:.6pt solid #ddd;vertical-align:top;word-wrap:break-word;} tr{page-break-inside:avoid;} .amount{text-align:right;} .metrics td{padding:3.5pt 5pt;} .metrics td:last-child{text-align:right;font-weight:bold;} .logo{width:138pt;height:auto;} </style></head><body><div class="head">
      """);
    try(var logo=AnalyticsExport.class.getResourceAsStream("/branding/gh-logo.png")){if(logo!=null)b.append("<img class='logo' alt='GH STAND' src='data:image/png;base64,").append(Base64.getEncoder().encodeToString(logo.readAllBytes())).append("'/>");}catch(IOException e){throw new IllegalStateException(e);}
    b.append("<h1>Reporte comercial interno</h1><p>Período de emisión: ").append(xml(r.from())).append(" a ").append(xml(r.to())).append(" · Comercial: ").append(xml(sellerLabel(r.seller()))).append("</p><p class='muted'>Generado: ").append(xml(r.generatedAt())).append(" (UTC) · Moneda: COP</p></div><div class='note'>").append(xml(r.rule())).append(" Los valores aprobados no son recaudos ni utilidad neta.</div><h2>Indicadores</h2><table class='metrics'><colgroup><col width='65%'/><col width='35%'/></colgroup><tbody>");
    for(var metric:metrics(r)){Object value=metric.get(1);String label=metric.get(0).toString();String v=value instanceof Num n?(label.startsWith("Oportunidades")||label.equals("Aprobadas")||label.equals("Pendientes")||label.equals("No aprobadas")?n.value():money(n.value())):value.toString();b.append("<tr><td>").append(xml(label)).append("</td><td>").append(xml(v)).append("</td></tr>");}
    b.append("</tbody></table><h2>Evolución mensual (sin IVA)</h2><table><colgroup><col width='25%'/><col width='15%'/><col width='30%'/><col width='30%'/></colgroup><thead><tr><th>Mes</th><th>Emitidas</th><th>Cotizado</th><th>Aprobado</th></tr></thead><tbody>");
    for(var m:r.months())b.append("<tr><td>").append(xml(m.month())).append("</td><td>").append(m.count()).append("</td><td class='amount'>").append(money(m.quoted())).append("</td><td class='amount'>").append(money(m.approvedAmount())).append("</td></tr>");
    b.append("</tbody></table><h2>Principales clientes (hasta 10 por valor aprobado)</h2><table><colgroup><col width='48%'/><col width='12%'/><col width='40%'/></colgroup><thead><tr><th>Cliente</th><th>Aprobadas</th><th>Aprobado sin IVA</th></tr></thead><tbody>");
    for(var c:r.clients().stream().limit(10).toList())b.append("<tr><td>").append(xml(c.client())).append("</td><td>").append(c.approved()).append("</td><td class='amount'>").append(money(c.approvedAmount())).append("</td></tr>");
    if(r.clients().isEmpty())b.append("<tr><td colspan='3'>Sin datos para este período.</td></tr>");
    b.append("</tbody></table><h2>Comisiones por comercial</h2><table><colgroup><col width='25%'/><col width='19%'/><col width='19%'/><col width='19%'/><col width='18%'/></colgroup><thead><tr><th>Comercial</th><th>Proyectada</th><th>Aprobada sin liquidar</th><th>Por pagar</th><th>Pagada</th></tr></thead><tbody>");
    for(var s:r.commercial())b.append("<tr><td>").append(xml(sellerLabel(s.seller()))).append("</td><td class='amount'>").append(money(s.projected())).append("</td><td class='amount'>").append(money(s.approvedProjected())).append("</td><td class='amount'>").append(money(s.payable())).append("</td><td class='amount'>").append(money(s.paid())).append("</td></tr>");
    if(r.commercial().isEmpty())b.append("<tr><td colspan='5'>Sin datos para este período.</td></tr>");
    b.append("</tbody></table><p class='muted'>El Excel incluye el detalle de todas las oportunidades y el listado completo de clientes.</p></body></html>");
    try(var out=new ByteArrayOutputStream()){new PdfRendererBuilder().withHtmlContent(b.toString(),null).toStream(out).run();return out.toByteArray();}catch(Exception e){throw new IllegalStateException("No se pudo generar el reporte PDF",e);}
  }
}
