package co.ghstand.quote;
import java.util.*;
import org.springframework.data.mongodb.repository.MongoRepository;
import static co.ghstand.quote.Models.*;
interface UserRepository extends MongoRepository<User,String> { Optional<User> findByUsername(String username); }
interface ClientRepository extends MongoRepository<Client,String> { Optional<Client> findByTaxId(String taxId); }
interface QuoteRepository extends MongoRepository<Quote,String> {}
interface SettingsRepository extends MongoRepository<Settings,String> {}
