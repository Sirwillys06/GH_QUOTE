package co.ghstand.quote;

import java.math.BigDecimal;
import java.time.*;
import java.util.List;
import org.springframework.data.annotation.Id;
import org.springframework.data.annotation.PersistenceCreator;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;
import org.springframework.data.mongodb.core.mapping.Field;
import org.springframework.data.mongodb.core.mapping.FieldType;

final class Models {
  private Models() {}
  @Document("usuarios")
  record User(@Id String id, @Indexed(unique=true) String username, String passwordHash) {}
  @Document("clientes")
  record Client(@Id String id, @Indexed(unique=true) String taxId, String name, String email, String phone, String address) {}
  record ClientInput(String taxId, String name, String email, String phone, String address) {}
  record ItemInput(String description, Integer quantity, Long baseUnitPrice, String commissionRate) {}
  record Item(String description, int quantity, long baseUnitPrice,
              @Field(targetType=FieldType.DECIMAL128) BigDecimal commissionRate,
              long commissionUnit, long saleUnitPrice, long baseTotal, long commissionTotal, long saleTotal) {}
  record Totals(long base, long commission, long subtotal, long vat, long total, long advance, long balance) {}
  enum Status { DRAFT, PENDING, APPROVED, REJECTED }
  enum CommissionStatus { NONE, PROJECTED, PAYABLE, PAID, CANCELLED }
  record Event(String name, String venue, String city, LocalDate date, LocalDate setupDate, String language) {
    @PersistenceCreator Event {}
    Event(String name,String venue,String city,LocalDate date){this(name,venue,city,date,null,"es");}
    boolean english(){return "en".equals(language);}
  }
  record Presentation(String currency, String exchangeRate, boolean unified, String unifiedTitle) {}
  record QuoteInput(String clientId, Event event, String introduction, List<ItemInput> items,
                    String salesperson, String vatRate, String advanceRate, Integer validityDays, String terms, Presentation presentation) {}
  @Document("cotizaciones")
  record Quote(@Id String id, @Indexed(unique=true,sparse=true) Object number, Client client, Event event,
               String introduction, List<Item> items, String salesperson,
               @Field(targetType=FieldType.DECIMAL128) BigDecimal vatRate,
               @Field(targetType=FieldType.DECIMAL128) BigDecimal advanceRate,
               int validityDays, String terms, Totals totals, Status status, CommissionStatus commissionStatus,
               String createdBy, String updatedBy, Instant createdAt, Instant updatedAt, Instant issuedAt,
               List<Audit> audit, CompanySnapshot company, Presentation presentation, Revision revision) {
    @PersistenceCreator Quote {}
    // Legacy constructor for existing test fixtures.
    Quote(String id, Long number, Client client, Event event, String introduction, List<Item> items, String salesperson,
          BigDecimal vatRate, BigDecimal advanceRate,int validityDays,String terms,Totals totals,Status status,CommissionStatus commissionStatus,
          String createdBy,String updatedBy,Instant createdAt,Instant updatedAt,Instant issuedAt,List<Audit> audit,CompanySnapshot company,Presentation presentation) {
      this(id,number,client,event,introduction,items,salesperson,vatRate,advanceRate,validityDays,terms,totals,status,commissionStatus,createdBy,updatedBy,createdAt,updatedAt,issuedAt,audit,company,presentation,null);
    }
  }
  record Revision(String parentId, Object parentNumber, String rootId) {}
  @Document("catalogo")
  record CatalogItem(@Id String id, String name, String category, String description, long baseUnitPrice, Instant updatedAt) {}
  record CatalogInput(String name,String category,String description,Long baseUnitPrice) {}
  @Document("renders_cotizacion")
  record QuoteRender(@Id String id, @Indexed String quoteId,String title,byte[] jpeg,int width,int height,Instant createdAt) {}
  record RenderInfo(String id,String title,int width,int height) {}
  record CompanySnapshot(String companyName, String companyTaxId, String email, String phone, String address) {}
  record Audit(Instant at, String username, String action) {}
  @Document("configuracion")
  record Settings(@Id String id, String companyName, String companyTaxId, String email, String phone, String address,
                  String defaultVat, String defaultAdvance, int validityDays, String terms) {}
  record SettingsInput(String companyName, String companyTaxId, String email, String phone, String address, String defaultVat,
                       String defaultAdvance, Integer validityDays, String terms, Long firstNumber) {}
  record StatusInput(Status status) {}
  record CommissionInput(CommissionStatus status) {}
  record UserInput(String username, String password) {}
}
