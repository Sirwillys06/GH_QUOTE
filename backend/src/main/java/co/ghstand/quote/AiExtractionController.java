package co.ghstand.quote;
import java.util.List;
import java.util.Map;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.multipart.MaxUploadSizeExceededException;

@RestController
@RequestMapping("/api/ai")
class AiExtractionController {
    private final AiExtractionService service;
    private final CatalogRepository catalog;
    private final StyleMemory memory;
    AiExtractionController(AiExtractionService service,CatalogRepository catalog,StyleMemory memory){
      this.service=service;this.catalog=catalog;this.memory=memory;
    }
    @GetMapping("/status") Map<String,Object> status(){
        return Map.of("enabled",service.enabled(),"provider","openai","model",service.modelName(),"message",service.enabled()?"":"Falta configurar OPENAI_API_KEY.");
    }
    @PostMapping("/translate") List<String> translate(@RequestBody AiExtractionService.Translation input){return service.translate(input);}
    @PostMapping("/memory") Map<String,Integer> learn(@RequestBody List<StyleMemory.Pair> items){return Map.of("added",memory.learn(items));}
    @DeleteMapping("/memory") @ResponseStatus(org.springframework.http.HttpStatus.NO_CONTENT) void forget(){memory.reset();}
    @PostMapping(value="/extract",consumes="multipart/form-data")
    AiExtractionService.Extraction extract(@RequestParam("files") List<MultipartFile> files,
                                         @RequestParam("confirm") boolean confirm, @RequestParam(defaultValue="false") boolean useMemory, @RequestParam(defaultValue="false") boolean catalogStyle){
        if(!confirm) throw new IllegalArgumentException("Confirma el envío de documentos al proveedor de IA.");
        List<String> examples=catalogStyle?catalog.findAll(org.springframework.data.domain.PageRequest.of(0,5,org.springframework.data.domain.Sort.by(org.springframework.data.domain.Sort.Direction.DESC,"updatedAt"))).getContent().stream().map(Models.CatalogItem::description).toList():List.of();
        var refs=new java.util.ArrayList<>(examples);
        if(useMemory)refs.addAll(memory.examples());
        return service.extract(files,refs);
    }
    @ExceptionHandler(AiExtractionService.AiFailure.class)
    ResponseEntity<Map<String,String>> failure(AiExtractionService.AiFailure e){
        return ResponseEntity.status(e.status).body(Map.of("message",e.getMessage()));
    }
    @ExceptionHandler(IllegalArgumentException.class)
    ResponseEntity<Map<String,String>> bad(IllegalArgumentException e){
        return ResponseEntity.badRequest().body(Map.of("message",e.getMessage()));
    }
    @ExceptionHandler(MaxUploadSizeExceededException.class)
    ResponseEntity<Map<String,String>> large(){
        return ResponseEntity.status(413).body(Map.of("message","Archivos demasiado grandes (10 MB cada uno, 20 MB en total)."));
    }
}
