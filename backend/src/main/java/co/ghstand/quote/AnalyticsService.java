package co.ghstand.quote;

import java.math.*;
import java.time.*;
import java.util.*;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.*;
import org.springframework.stereotype.Service;
import static co.ghstand.quote.Models.*;

@Service
class AnalyticsService {
  static final ZoneId ZONE=ZoneId.of("America/Bogota");
  static final String RULE="Una oportunidad por grupo de revisiones: se prioriza la versión aprobada; si no existe, la última emitida. Se filtra por fecha de emisión de esa versión y se usa su estado actual. Todos los valores internos están en COP.";
  // Light projection: never load descriptions, attachments, audits or personal contact details.
  record Source(@Id String id,Object number,ClientRef client,EventRef event,String salesperson,Totals totals,Status status,CommissionStatus commissionStatus,Instant issuedAt,Instant createdAt,Revision revision){}
  record ClientRef(String id,String taxId,String name){}
  record EventRef(String name){}
  record Filter(LocalDate from,LocalDate to,String seller){}
  record Row(String id,Object number,String client,String taxId,String project,String seller,String issuedDate,String status,String commissionStatus,String base,String commission,String subtotal,String vat,String total,boolean revision){}
  record TotalsView(int count,int approved,int pending,int rejected,String quoted,String approvedAmount,String pendingAmount,String rejectedAmount,String approvedBase,String approvedVat,String approvedGross,String averageApproved,Double approvalRate,
                   String projected,String approvedProjected,String payable,String paid,String cancelled,String approvedCommission){}
  record Month(String month,int count,int approved,String quoted,String approvedAmount){}
  record ClientRank(String client,String taxId,int count,int approved,String quoted,String approvedAmount){}
  record SellerRank(String seller,int count,int approved,String quoted,String approvedAmount,String projected,String approvedProjected,String payable,String paid,String cancelled){}
  record Report(String from,String to,String seller,String generatedAt,String rule,List<String> sellers,TotalsView totals,List<Month> months,List<ClientRank> clients,List<SellerRank> commercial,List<Row> rows){}
  final MongoTemplate mongo;
  AnalyticsService(MongoTemplate mongo){this.mongo=mongo;}
  Report report(LocalDate from,LocalDate to,String seller){
    Query q=Query.query(Criteria.where("status").in(Status.PENDING,Status.APPROVED,Status.REJECTED).and("number").ne(null));
    q.fields().include("_id","number","client.id","client.taxId","client.name","event.name","salesperson","totals","status","commissionStatus","issuedAt","createdAt","revision");
    return calculate(mongo.find(q,Source.class,"cotizaciones"),new Filter(from,to,seller),Instant.now());
  }
  static LocalDate date(Source q){Instant at=q.issuedAt()==null?q.createdAt():q.issuedAt();return at==null?null:at.atZone(ZONE).toLocalDate();}
  static String seller(Source q){return q.salesperson()==null?"":q.salesperson().trim();}
  static String root(Source q){return q.revision()!=null&&q.revision().rootId()!=null&&!q.revision().rootId().isBlank()?q.revision().rootId():q.id();}
  static final Comparator<Source> NEWEST=Comparator.comparing((Source q)->q.issuedAt()==null?(q.createdAt()==null?Instant.EPOCH:q.createdAt()):q.issuedAt()).thenComparing(q->String.valueOf(q.number())).thenComparing(Source::id);
  static Source choose(Source a,Source b){
    boolean aa=a.status()==Status.APPROVED,ba=b.status()==Status.APPROVED;
    if(aa!=ba)return aa?a:b;
    return NEWEST.compare(a,b)>=0?a:b;
  }
  static Report calculate(List<Source> source,Filter filter,Instant now){
    LocalDate today=now.atZone(ZONE).toLocalDate();
    LocalDate from=filter.from()==null?today.withDayOfYear(1):filter.from(),to=filter.to()==null?today:filter.to();
    if(from.isAfter(to)||from.plusYears(10).isBefore(to))throw new IllegalArgumentException("El rango debe ser válido y no superar 10 años.");
    String selected=filter.seller();
    Map<String,Source> families=new HashMap<>();
    for(Source q:source){if(q.status()==null||q.status()==Status.DRAFT||q.number()==null||q.id()==null||q.totals()==null||date(q)==null)continue;families.merge(root(q),q,AnalyticsService::choose);}
    List<String> sellers=families.values().stream().map(AnalyticsService::seller).distinct().sorted(String.CASE_INSENSITIVE_ORDER).toList();
    var selectedRows=families.values().stream().filter(q->!date(q).isBefore(from)&&!date(q).isAfter(to)&&(selected==null||selected.equals(seller(q)))).sorted(NEWEST.reversed()).toList();
    Acc total=new Acc();Map<YearMonth,Acc> month=new TreeMap<>();Map<String,Acc> client=new LinkedHashMap<>(),commercial=new LinkedHashMap<>();Map<String,ClientRef> clientInfo=new HashMap<>();
    for(YearMonth ym=YearMonth.from(from);!ym.isAfter(YearMonth.from(to));ym=ym.plusMonths(1))month.put(ym,new Acc());
    List<Row> rows=new ArrayList<>();
    for(Source q:selectedRows){
      total.add(q);month.get(YearMonth.from(date(q))).add(q);
      var c=q.client()==null?new ClientRef(null,"","Sin cliente"):q.client();
      String key=c.id()!=null?c.id():Objects.toString(c.taxId(),"")+"|"+Objects.toString(c.name(),"");
      clientInfo.putIfAbsent(key,c);client.computeIfAbsent(key,k->new Acc()).add(q);
      commercial.computeIfAbsent(seller(q),k->new Acc()).add(q);
      var t=q.totals();
      rows.add(new Row(q.id(),q.number(),Objects.toString(c.name(),""),Objects.toString(c.taxId(),""),q.event()==null?"":Objects.toString(q.event().name(),""),seller(q),date(q).toString(),q.status().name(),q.commissionStatus()==null?"NONE":q.commissionStatus().name(),""+t.base(),""+t.commission(),""+t.subtotal(),""+t.vat(),""+t.total(),q.revision()!=null));
    }
    Comparator<Map.Entry<String,Acc>> rank=Comparator.<Map.Entry<String,Acc>,BigInteger>comparing(e->e.getValue().approvedAmount).reversed().thenComparing(e->e.getValue().quoted,Comparator.reverseOrder()).thenComparing(Map.Entry::getKey);
    var clients=client.entrySet().stream().sorted(rank).map(e->{var c=clientInfo.get(e.getKey());var a=e.getValue();return new ClientRank(Objects.toString(c.name(),""),Objects.toString(c.taxId(),""),a.count,a.approved,a.quoted.toString(),a.approvedAmount.toString());}).toList();
    var sellersRank=commercial.entrySet().stream().sorted(rank).map(e->{var a=e.getValue();return new SellerRank(e.getKey(),a.count,a.approved,a.quoted.toString(),a.approvedAmount.toString(),a.projected.toString(),a.approvedProjected.toString(),a.payable.toString(),a.paid.toString(),a.cancelled.toString());}).toList();
    var months=month.entrySet().stream().map(e->{var a=e.getValue();return new Month(e.getKey().toString(),a.count,a.approved,a.quoted.toString(),a.approvedAmount.toString());}).toList();
    return new Report(from.toString(),to.toString(),selected,now.toString(),RULE,sellers,total.view(),months,clients,sellersRank,rows);
  }
  static class Acc {
    int count,approved,pending,rejected;
    BigInteger quoted=BigInteger.ZERO,approvedAmount=BigInteger.ZERO,pendingAmount=BigInteger.ZERO,rejectedAmount=BigInteger.ZERO,approvedBase=BigInteger.ZERO,approvedVat=BigInteger.ZERO,approvedGross=BigInteger.ZERO,
    projected=BigInteger.ZERO,approvedProjected=BigInteger.ZERO,payable=BigInteger.ZERO,paid=BigInteger.ZERO,cancelled=BigInteger.ZERO,approvedCommission=BigInteger.ZERO;
    void add(Source q){
      var t=q.totals();var sub=BigInteger.valueOf(t.subtotal());var comm=BigInteger.valueOf(t.commission());count++;quoted=quoted.add(sub);
      switch(q.status()){
        case APPROVED -> {approved++;approvedAmount=approvedAmount.add(sub);approvedBase=approvedBase.add(BigInteger.valueOf(t.base()));approvedVat=approvedVat.add(BigInteger.valueOf(t.vat()));approvedGross=approvedGross.add(BigInteger.valueOf(t.total()));approvedCommission=approvedCommission.add(comm);
          if(q.commissionStatus()==CommissionStatus.PAID)paid=paid.add(comm);else if(q.commissionStatus()==CommissionStatus.PAYABLE)payable=payable.add(comm);else approvedProjected=approvedProjected.add(comm);}
        case PENDING -> {pending++;pendingAmount=pendingAmount.add(sub);projected=projected.add(comm);}
        case REJECTED -> {rejected++;rejectedAmount=rejectedAmount.add(sub);cancelled=cancelled.add(comm);}
        default -> throw new IllegalArgumentException("Estado no emitido");
      }
    }
    TotalsView view(){return new TotalsView(count,approved,pending,rejected,quoted.toString(),approvedAmount.toString(),pendingAmount.toString(),rejectedAmount.toString(),approvedBase.toString(),approvedVat.toString(),approvedGross.toString(),approved==0?"0":new BigDecimal(approvedAmount).divide(BigDecimal.valueOf(approved),0,RoundingMode.HALF_UP).toPlainString(),count==0?null:approved*100.0/count,projected.toString(),approvedProjected.toString(),payable.toString(),paid.toString(),cancelled.toString(),approvedCommission.toString());}
  }
}
