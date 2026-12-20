package co.ghstand.quote;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.security.Principal;
import java.util.*;
import org.apache.commons.csv.*;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.data.domain.Sort;
import org.springframework.http.*;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import static co.ghstand.quote.Models.*;

@RestController @RequestMapping("/api")
class ApiController {
  final QuoteService service; final ClientRepository clients;final UserRepository users;final PasswordEncoder encoder;final PdfService pdf;final RenderRepository renders;
  ApiController(QuoteService service, ClientRepository clients, UserRepository users, PasswordEncoder encoder,PdfService pdf,RenderRepository renders){this.service=service; this.clients=clients;this.users=users;this.encoder=encoder;this.pdf=pdf;this.renders=renders;}
  @GetMapping("/csrf") Map<String,String> csrf(CsrfToken token){return Map.of("token",token.getToken(),"header",token.getHeaderName());}
  @GetMapping("/me") Map<String,String> me(Principal p){return Map.of("username",p.getName());}
  @GetMapping("/users") List<String> users(){return users.findAll().stream().map(User::username).sorted().toList();}
  @PostMapping("/users") Map<String,String> user(@RequestBody UserInput in){
    String name=QuoteService.clean(in.username());
    if(!name.matches("[a-zA-Z0-9._-]{3,50}")||in.password()==null||in.password().length()<12||in.password().length()>72)throw new IllegalArgumentException("Usuario de 3 a 50 caracteres; contraseña de 12 a 72");
    users.save(new User(null,name,encoder.encode(in.password())));return Map.of("username",name);
  }
  @GetMapping("/clients") List<Client> clients(){return clients.findAll(Sort.by("name"));}
  @PostMapping("/clients") Client add(@RequestBody ClientInput in){return clients.save(client(in,null));}
  @PutMapping("/clients/{id}") Client edit(@PathVariable String id,@RequestBody ClientInput in){if(!clients.existsById(id))throw new NoSuchElementException("Cliente no encontrado");return clients.save(client(in,id));}
  static Client client(ClientInput in,String id){
    String tax=QuoteService.clean(in.taxId()).replaceAll("[\\s.]", "").toUpperCase(Locale.ROOT),name=QuoteService.clean(in.name());
    if(tax.isEmpty()||name.isEmpty())throw new IllegalArgumentException("Identificación y nombre obligatorios");
    return new Client(id,tax,name,QuoteService.clean(in.email()),QuoteService.clean(in.phone()),QuoteService.clean(in.address()));
  }
  @PostMapping("/clients/import") Map<String,Object> csv(@RequestParam MultipartFile file,@RequestParam(defaultValue="false") boolean confirm) throws IOException{
    var rows=new ArrayList<Client>();var errors=new ArrayList<String>();var seen=new HashSet<String>();int duplicates=0;
    if(file.isEmpty())throw new IllegalArgumentException("Archivo CSV vacío");
    try(var reader=new BufferedReader(new InputStreamReader(file.getInputStream(),StandardCharsets.UTF_8))){
      reader.mark(1);if(reader.read()!=0xfeff)reader.reset();
      var format=CSVFormat.DEFAULT.builder().setHeader().setSkipHeaderRecord(true).setIgnoreEmptyLines(true).setTrim(true).get();
      try(var parser=format.parse(reader)){
        if(!parser.getHeaderNames().containsAll(List.of("taxId","name"))) throw new IllegalArgumentException("El CSV requiere columnas taxId,name; opcionales email,phone,address");
        for(CSVRecord r:parser){if(rows.size()+errors.size()+duplicates>=10000)throw new IllegalArgumentException("Máximo 10.000 filas por importación");
          try{Client c=client(new ClientInput(r.get("taxId"),r.get("name"),optional(r,"email"),optional(r,"phone"),optional(r,"address")),null);
            if(!seen.add(c.taxId())||clients.findByTaxId(c.taxId()).isPresent()){duplicates++;continue;}
            rows.add(c);
          }catch(IllegalArgumentException e){errors.add("Fila "+(r.getRecordNumber()+1)+": "+e.getMessage());}
        }
      }
    }
    int imported=0; if(confirm&&errors.isEmpty())for(Client c:rows){try{clients.insert(c);imported++;}catch(DuplicateKeyException e){duplicates++;}}
    return Map.of("valid",rows.size(),"duplicates",duplicates,"errors",errors,"imported",imported,"preview",rows.stream().limit(10).toList());
  }
  static String optional(CSVRecord r,String key){return r.isMapped(key)&&r.isSet(key)?r.get(key):"";}
  @GetMapping("/settings") Map<String,Object> settings(){var map=new LinkedHashMap<String,Object>();map.put("settings",service.config());map.put("lastNumber",service.seq.current());return map;}
  @PutMapping("/settings") Map<String,Object> settings(@RequestBody SettingsInput in){
    if(QuoteService.clean(in.companyName()).isEmpty())throw new IllegalArgumentException("Nombre de empresa obligatorio");
    QuoteCalculator.rate(in.defaultVat());QuoteCalculator.rate(in.defaultAdvance());
    if(in.validityDays()==null||in.validityDays()<1||in.validityDays()>365)throw new IllegalArgumentException("Vigencia inválida");
    if(in.firstNumber()!=null)service.seq.configure(in.firstNumber());
    service.settings.save(new Settings("main",in.companyName(),QuoteService.clean(in.companyTaxId()),QuoteService.clean(in.email()),QuoteService.clean(in.phone()),QuoteService.clean(in.address()),in.defaultVat(),in.defaultAdvance(),in.validityDays(),QuoteService.clean(in.terms())));
    return settings();
  }
  @GetMapping("/quotes") List<Quote> quotes(){return service.quotes.findAll(Sort.by(Sort.Direction.DESC,"updatedAt"));}
  @GetMapping("/quotes/{id}") Quote get(@PathVariable String id){return service.find(id);}
  @PostMapping("/quotes") Quote draft(@RequestBody QuoteInput in,Principal p){return service.save(in,null,p.getName());}
  @PutMapping("/quotes/{id}") Quote change(@PathVariable String id,@RequestBody QuoteInput in,Principal p){return service.save(in,id,p.getName());}
  @PostMapping("/quotes/{id}/duplicate") Quote duplicate(@PathVariable String id,@RequestParam(defaultValue="false") boolean revision,Principal p){return service.duplicate(id,revision,p.getName());}
  @PostMapping("/quotes/{id}/issue") Quote issue(@PathVariable String id,Principal p){return service.issue(id,p.getName());}
  @PatchMapping("/quotes/{id}/status") Quote status(@PathVariable String id,@RequestBody StatusInput in,Principal p){return service.status(id,in.status(),p.getName());}
  @PatchMapping("/quotes/{id}/commission") Quote commission(@PathVariable String id,@RequestBody CommissionInput in,Principal p){return service.commission(id,in.status(),p.getName());}
  @GetMapping(value="/quotes/{id}/preview",produces="application/pdf") ResponseEntity<byte[]> preview(@PathVariable String id){
    return ResponseEntity.ok().cacheControl(CacheControl.noStore()).header(HttpHeaders.CONTENT_DISPOSITION,"inline; filename=GH-BORRADOR.pdf").body(pdf.preview(service.find(id),service.config(),List.of()));
  }
  @GetMapping(value="/quotes/{id}/pdf",produces="application/pdf") ResponseEntity<byte[]> pdf(@PathVariable String id){Quote q=service.find(id);return ResponseEntity.ok().header(HttpHeaders.CONTENT_DISPOSITION,"inline; filename=GH-COT-"+q.number().toString().replace(" ","-")+".pdf").body(pdf.create(q,q.event().language()==null?renders.findByQuoteIdOrderByCreatedAtAsc(id):List.of()));}
  @ExceptionHandler({IllegalArgumentException.class,ArithmeticException.class}) ResponseEntity<Map<String,String>> bad(Exception e){return ResponseEntity.badRequest().body(Map.of("message",String.valueOf(e.getMessage())));}
  @ExceptionHandler(NoSuchElementException.class) ResponseEntity<Map<String,String>> missing(Exception e){return ResponseEntity.status(404).body(Map.of("message",e.getMessage()));}
  @ExceptionHandler({DuplicateKeyException.class,IllegalStateException.class}) ResponseEntity<Map<String,String>> conflict(Exception e){return ResponseEntity.status(409).body(Map.of("message",e instanceof DuplicateKeyException?"Registro duplicado":String.valueOf(e.getMessage())));}
}
