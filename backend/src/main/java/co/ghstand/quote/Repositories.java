package co.ghstand.quote;
import java.util.*;
import org.springframework.data.mongodb.repository.MongoRepository;
import static co.ghstand.quote.Models.*;
interface UserRepository extends MongoRepository<User,String> { Optional<User> findByUsername(String username); }
interface ClientRepository extends MongoRepository<Client,String> { Optional<Client> findByTaxId(String taxId); }
interface QuoteRepository extends MongoRepository<Quote,String> {
 List<Quote> findByRevision_RootIdAndStatus(String rootId,Status status);
}
interface CatalogRepository extends MongoRepository<CatalogItem,String> {}
interface RenderRepository extends MongoRepository<QuoteRender,String> {
 List<QuoteRender> findByQuoteIdOrderByCreatedAtAsc(String quoteId);
 long countByQuoteId(String quoteId);
}
interface SettingsRepository extends MongoRepository<Settings,String> {}
