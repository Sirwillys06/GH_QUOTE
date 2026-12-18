package co.ghstand.quote;
import org.springframework.data.mongodb.core.*;
import org.springframework.data.mongodb.core.query.*;
import org.springframework.stereotype.Service;
import org.bson.Document;
@Service
class SequenceService {
  final MongoTemplate mongo;
  SequenceService(MongoTemplate mongo){this.mongo=mongo;}
  Query query(){return Query.query(Criteria.where("_id").is("cotizaciones"));}
  Long current(){Document d=mongo.findOne(query(),Document.class,"consecutivos");return d==null?null:((Number)d.get("value")).longValue();}
  void initialize(long first){
    if(first<1||first>999999999L)throw new IllegalArgumentException("Consecutivo inicial inválido");
    if(current()!=null)throw new IllegalArgumentException("El consecutivo ya fue configurado; no se reinicia");
    mongo.insert(new Document("_id","cotizaciones").append("value",first-1),"consecutivos");
  }
  long next(){
    Document doc=mongo.findAndModify(query(),new Update().inc("value",1),FindAndModifyOptions.options().returnNew(true),Document.class,"consecutivos");
    if(doc==null)throw new IllegalStateException("Configura el consecutivo inicial antes de emitir");
    return ((Number)doc.get("value")).longValue();
  }
}
