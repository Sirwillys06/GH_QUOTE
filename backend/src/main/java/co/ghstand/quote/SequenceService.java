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
  boolean exists(long n){
    return mongo.exists(Query.query(Criteria.where("number").is(n)),"cotizaciones");
  }
  synchronized void configure(long first){
    if(first<1||first>999999999L)throw new IllegalArgumentException("Elige un número entre 1 y 999999999");
    if(exists(first))throw new IllegalArgumentException("Ese número ya fue emitido. Elige otro.");
    mongo.upsert(query(),new Update().set("value",first-1),"consecutivos");
  }
  synchronized long next(){
    for(int i=0;i<10000;i++){
      Document doc=mongo.findAndModify(query(),new Update().inc("value",1),FindAndModifyOptions.options().returnNew(true),Document.class,"consecutivos");
      if(doc==null)throw new IllegalStateException("Configura el consecutivo antes de emitir");
      long n=((Number)doc.get("value")).longValue();
      if(n>999999999L)break;
      if(!exists(n))return n;
    }
    throw new IllegalStateException("Elige otro consecutivo disponible en Configuración");
  }
  String revision(Object root){
    if(!(root instanceof Number))throw new IllegalArgumentException("Falta la propuesta original");
    Document d=mongo.findAndModify(Query.query(Criteria.where("_id").is("revision-"+root)),new Update().inc("value",1L),
        FindAndModifyOptions.options().upsert(true).returnNew(true),Document.class,"consecutivos");
    return label(root,((Number)d.get("value")).longValue());
  }
  static String label(Object root,long revisions){return root+" V"+(revisions+1);}
}
