package co.ghstand.quote;

import java.io.*;
import java.time.Instant;
import java.util.*;
import java.awt.*;
import java.awt.image.BufferedImage;
import javax.imageio.*;
import javax.imageio.stream.ImageInputStream;
import org.springframework.data.domain.Sort;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import static co.ghstand.quote.Models.*;

@RestController @RequestMapping("/api")
class ProductivityController {
  private final QuoteService service;
  private final CatalogRepository catalog;
  private final RenderRepository renders;
  ProductivityController(QuoteService service,CatalogRepository catalog,RenderRepository renders){this.service=service;this.catalog=catalog;this.renders=renders;}

  @GetMapping("/catalog") java.util.List<CatalogItem> catalog(){return catalog.findAll(Sort.by("name"));}
  @PostMapping("/catalog") CatalogItem add(@RequestBody CatalogInput in){return catalog.save(validate(in,null));}
  @PutMapping("/catalog/{id}") CatalogItem edit(@PathVariable String id,@RequestBody CatalogInput in){
    if(!catalog.existsById(id))throw new NoSuchElementException("Ítem no encontrado");
    return catalog.save(validate(in,id));
  }
  @DeleteMapping("/catalog/{id}") @ResponseStatus(HttpStatus.NO_CONTENT) void remove(@PathVariable String id){catalog.deleteById(id);}
  static CatalogItem validate(CatalogInput in,String id){
    String name=QuoteService.clean(in.name()), category=QuoteService.clean(in.category());
    if(name.isBlank()||name.length()>120||category.length()>80)throw new IllegalArgumentException("Nombre obligatorio (máx. 120 caracteres), categoría (máx. 80)");
    var item=QuoteCalculator.item(new ItemInput(in.description(),1,in.baseUnitPrice(),"0"));
    return new CatalogItem(id,name,category,item.description(),item.baseUnitPrice(),Instant.now());
  }
  record Normalized(byte[] jpeg,int width,int height){}
  static Normalized normalize(InputStream source) throws IOException {
    try(ImageInputStream in=ImageIO.createImageInputStream(source)){
      if(in==null)throw new IllegalArgumentException("Imagen inválida");
      var readers=ImageIO.getImageReaders(in);
      if(!readers.hasNext())throw new IllegalArgumentException("Solo se aceptan PNG y JPEG");
      var reader=readers.next();
      try{
        if(!Set.of("png","jpeg","jpg").contains(reader.getFormatName().toLowerCase(Locale.ROOT)))throw new IllegalArgumentException("Solo se aceptan PNG y JPEG");
        reader.setInput(in,true,true);
        int w=reader.getWidth(0),h=reader.getHeight(0);
        if(w<1||h<1||w>8000||h>8000||(long)w*h>20_000_000)throw new IllegalArgumentException("Imagen demasiado grande (máx. 20 megapíxeles)");
        var original=reader.read(0);
        double scale=Math.min(1,1800.0/Math.max(w,h)); int nw=Math.max(1,(int)Math.round(w*scale)),nh=Math.max(1,(int)Math.round(h*scale));
        var result=new BufferedImage(nw,nh,BufferedImage.TYPE_INT_RGB);
        var g=result.createGraphics();try{g.setColor(Color.WHITE);g.fillRect(0,0,nw,nh);g.setRenderingHint(RenderingHints.KEY_INTERPOLATION,RenderingHints.VALUE_INTERPOLATION_BICUBIC);g.drawImage(original,0,0,nw,nh,null);}finally{g.dispose();}
        var out=new ByteArrayOutputStream();if(!ImageIO.write(result,"jpeg",out))throw new IOException("No hay codificador JPEG");
        return new Normalized(out.toByteArray(),nw,nh);
      }finally{reader.dispose();}
    }catch(IOException e){throw new IllegalArgumentException("No se pudo leer la imagen PNG o JPEG",e);}
  }
  @ExceptionHandler({IllegalArgumentException.class,ArithmeticException.class}) ResponseEntity<Map<String,String>> bad(Exception e){return ResponseEntity.badRequest().body(Map.of("message",String.valueOf(e.getMessage())));}
  @ExceptionHandler(NoSuchElementException.class) ResponseEntity<Map<String,String>> missing(Exception e){return ResponseEntity.status(404).body(Map.of("message",e.getMessage()));}
}
