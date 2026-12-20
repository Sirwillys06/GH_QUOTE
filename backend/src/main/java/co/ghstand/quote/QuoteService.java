package co.ghstand.quote;
import java.time.*;
import java.util.*;
import java.math.BigDecimal;
import org.springframework.stereotype.Service;
import static co.ghstand.quote.Models.*;

@Service
class QuoteService {
  final QuoteRepository quotes; final ClientRepository clients; final SettingsRepository settings; final SequenceService seq;
  QuoteService(QuoteRepository q, ClientRepository c, SettingsRepository s, SequenceService seq){quotes=q;clients=c;settings=s;this.seq=seq;}
  Quote find(String id){return quotes.findById(id).orElseThrow(()->new NoSuchElementException("Cotización no encontrada"));}
  Settings config(){return settings.findById("main").orElse(new Settings("main","GH STAND","","","","","0,19","0,60",20,""));}
  Quote draft(QuoteInput in, Quote old, String author) {
    if(old!=null && old.status()!=Status.DRAFT)throw new IllegalArgumentException("Solo se pueden editar borradores");
    if(in.clientId()==null)throw new IllegalArgumentException("Selecciona un cliente");
    Client client=clients.findById(in.clientId()).orElseThrow(()->new NoSuchElementException("Cliente no encontrado"));
    if(in.items()==null||in.items().isEmpty()||in.items().size()>500)throw new IllegalArgumentException("Agrega de 1 a 500 ítems");
    List<Item> items=in.items().stream().map(QuoteCalculator::item).toList();
    Settings conf=config();
    BigDecimal vat=QuoteCalculator.rate(in.vatRate()==null?conf.defaultVat():in.vatRate());
    BigDecimal advance=QuoteCalculator.rate(in.advanceRate()==null?conf.defaultAdvance():in.advanceRate());
    var total=QuoteCalculator.totals(items,vat,advance);
    var presentation=CommercialPresentation.normalize(in.presentation());
    if(in.event()!=null && in.event().english()&&presentation.unified()&&clean(in.presentation().unifiedTitle()).isEmpty())
      presentation=new Presentation(presentation.currency(),presentation.exchangeRate(),true,"Full service");
    CommercialPresentation.calculate(items,vat,advance,presentation);
    String sales=old==null?"":clean(old.salesperson());
    
    int validity=in.validityDays()==null?conf.validityDays():in.validityDays();
    if(validity<1||validity>365)throw new IllegalArgumentException("Vigencia: de 1 a 365 días");
    if(in.event()==null||clean(in.event().name()).isBlank())throw new IllegalArgumentException("Nombre del evento o proyecto obligatorio");
    Instant now=Instant.now();
    return new Quote(old==null?null:old.id(),null,client,in.event(),clean(in.introduction()),items,sales,vat,advance,validity,in.terms()==null?conf.terms():in.terms(),total,Status.DRAFT,
      total.commission()==0?CommissionStatus.NONE:CommissionStatus.PROJECTED,old==null?author:old.createdBy(),author,old==null?now:old.createdAt(),now,null,
      audit(old,author,old==null?"Borrador creado":"Borrador actualizado"),null,presentation,old==null?null:old.revision());
  }
  synchronized Quote save(QuoteInput in, String id, String user){return quotes.save(draft(in,id==null?null:find(id),user));}
  synchronized Quote duplicate(String id,boolean revision,String user){
    Quote source=find(id);
    if(revision&&(source.status()==Status.DRAFT||source.number()==null))throw new IllegalArgumentException("Emite la cotización antes de crear una revisión");
    var now=Instant.now();
    var link=revision?new Revision(source.id(),source.number(),source.revision()==null?source.id():source.revision().rootId()):null;
    return quotes.save(new Quote(null,null,source.client(),source.event(),source.introduction(),List.copyOf(source.items()),
      revision?source.salesperson():"",source.vatRate(),source.advanceRate(),source.validityDays(),source.terms(),source.totals(),
      Status.DRAFT,source.totals().commission()==0?CommissionStatus.NONE:CommissionStatus.PROJECTED,user,user,now,now,null,
      List.of(new Audit(now,user,(revision?"Revisión de ":"Duplicada de ")+(source.number()==null?"borrador "+source.id():"COT-"+source.number()))),
      null,source.presentation(),link));
  }
  synchronized Quote issue(String id,String user){
    Quote q=find(id);
    if(q.status()!=Status.DRAFT) return q;
    Settings s=config(); Object num=q.revision()==null?seq.next():seq.revision(find(q.revision().rootId()).number());
    var company=new CompanySnapshot(s.companyName(),s.companyTaxId(),s.email(),s.phone(),s.address());
    return quotes.save(copy(q,num,Status.PENDING,q.commissionStatus(),company,user,"Emitida"));
  }
  synchronized Quote status(String id,Status target,String user){
    Quote q=find(id);
    if(q.status()==Status.DRAFT||target==null||target==Status.DRAFT)throw new IllegalArgumentException("Emite la cotización primero");
    if(target==Status.APPROVED){
      String root=q.revision()==null?q.id():q.revision().rootId();
      boolean rootApproved=!root.equals(q.id())&&find(root).status()==Status.APPROVED;
      boolean otherApproved=quotes.findByRevision_RootIdAndStatus(root,Status.APPROVED).stream().anyMatch(x->!x.id().equals(q.id()));
      if(rootApproved||otherApproved)throw new IllegalArgumentException("Ya hay una versión aprobada de esta propuesta. Revisa su estado antes de aprobar otra.");
    }
    if(q.commissionStatus()==CommissionStatus.PAID&&target!=Status.APPROVED)throw new IllegalArgumentException("La comisión ya fue pagada; registra una revisión antes de cambiar el estado");
    CommissionStatus c=q.commissionStatus();
    if(q.totals().commission()==0)c=CommissionStatus.NONE;
    else if(target==Status.REJECTED)c=CommissionStatus.CANCELLED;
    else if(target==Status.PENDING||c==CommissionStatus.CANCELLED)c=CommissionStatus.PROJECTED;
    return quotes.save(copy(q,q.number(),target,c,q.company(),user,"Estado: "+target));
  }
  synchronized Quote commission(String id, CommissionStatus target,String user){
    Quote q=find(id);
    if(q.totals().commission()==0||q.status()!=Status.APPROVED)throw new IllegalArgumentException("La cotización debe estar aprobada y tener comisión");
    if(target!=CommissionStatus.PAYABLE&&target!=CommissionStatus.PAID&&target!=CommissionStatus.PROJECTED)throw new IllegalArgumentException("Estado de comisión inválido");
    if(q.commissionStatus()==CommissionStatus.PAID&&target!=CommissionStatus.PAID)throw new IllegalArgumentException("No se revierte una comisión pagada en esta versión");
    return quotes.save(copy(q,q.number(),q.status(),target,q.company(),user,"Comisión: "+target));
  }
  Quote copy(Quote q,Object num,Status status,CommissionStatus commission,CompanySnapshot company,String user,String action){
    Event event=q.event();if(q.status()==Status.DRAFT&&event.language()==null) event=new Event(event.name(),event.venue(),event.city(),event.date(),event.setupDate(),"es");
    return new Quote(q.id(),num,q.client(),event,q.introduction(),q.items(),q.salesperson(),q.vatRate(),q.advanceRate(),q.validityDays(),q.terms(),q.totals(),status,commission,q.createdBy(),user,q.createdAt(),Instant.now(),q.issuedAt()==null && num!=null?Instant.now():q.issuedAt(),audit(q,user,action),company,q.presentation(),q.revision());
  }
  static List<Audit> audit(Quote q,String user,String action){var list=new ArrayList<Audit>();if(q!=null)list.addAll(q.audit());list.add(new Audit(Instant.now(),user,action));return List.copyOf(list);}
  static String clean(String value){return value==null?"":value.trim();}
}
