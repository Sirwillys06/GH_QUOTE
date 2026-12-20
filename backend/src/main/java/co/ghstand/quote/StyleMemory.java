package co.ghstand.quote;
import java.util.*;
import org.bson.Document;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.*;
import org.springframework.stereotype.Service;
@Service
class StyleMemory {
  record Pair(String before,String after){}
  private final MongoTemplate mongo;
  StyleMemory(MongoTemplate mongo){this.mongo=mongo;}
  static final String COLLECTION="memoria_redaccion";
  Query key(){return Query.query(Criteria.where("_id").is("ghstand"));}
  static String clean(String s){
    if(s==null||s.contains("@")||s.contains("$")||s.matches("(?is).*(https?://|\\b(?:cop|usd|nit|comisi[oó]n)\\b|[0-9]{5,}).*"))return "";
    return s.replaceAll("[0-9]+([.,][0-9]+)*","#").strip().replaceAll("\\s+"," ");
  }
  int learn(List<Pair> items){
    if(items.size()>500)throw new IllegalArgumentException("Demasiadas referencias");
    Set<String> accepted=new LinkedHashSet<>();
    for(var p:items){
      String before=clean(p.before()),after=clean(p.after());
      if(after.length()<8||after.length()>650)continue;
      accepted.add(before.isEmpty()||before.equals(after)||before.length()>250?"Verificado: "+after:"Antes: "+before+" → Corregido: "+after);
    }
    if(!accepted.isEmpty()){
      Update update=new Update();update.push("examples").slice(-80).each(accepted.toArray());
      mongo.upsert(key(),update,COLLECTION);
    }
    return accepted.size();
  }
  List<String> examples(){
    Document doc=mongo.findOne(key(),Document.class,COLLECTION);
    if(doc==null)return List.of();
    var list=doc.getList("examples",String.class).reversed().stream().distinct().toList();
    var out=new LinkedHashSet<String>();
    list.stream().filter(s->s.startsWith("Antes:")).limit(4).forEach(out::add);
    out.addAll(list);
    return out.stream().limit(7).toList();
  }
  void reset(){mongo.remove(key(),COLLECTION);}
}
