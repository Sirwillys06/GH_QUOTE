# GH Quote · v0.1.0
Aplicación interna de cotizaciones de GH STAND. Primera iteración: cotizador manual funcional diseñado para integrar reconocimiento IA más adelante. Java 21, Spring Boot 3.5.7, MongoDB, React 19 y TypeScript. Interfaz en español, COP sin decimales.

## Iniciar con Docker (opcional, la vía sencilla)
1. Instalar Docker Desktop, abrir una terminal en esta carpeta.
2. Copiar `.env.example` a `.env` y cambiar APP_USERNAME/APP_PASSWORD (mínimo 12 caracteres). No subir ese archivo a Git.
3. Ejecutar `docker compose up --build`.
4. Abrir http://localhost:8080. La primera cuenta se crea al inicio. El servicio de MongoDB queda en la red interna de Docker.
5. En Configuración, completar datos empresariales, términos, impuestos y **el consecutivo inicial real** que indique GH STAND.
6. Registrar un cliente, crear un borrador y emitirlo cuando esté correcto. Ver PDF e imprimir desde el historial.

Para detener: `docker compose down`. No ejecutar `docker compose down -v` si deseas conservar datos.

## Alternativa: ejecutar desde IntelliJ / VS Code con MongoDB Atlas
Requisitos: Java 21, Maven 3.9+, Node 22+, una base MongoDB (Atlas o local).
- Desde IntelliJ, abrir `backend/pom.xml` como proyecto Maven.
- Configurar variables de entorno en la configuración Run de GhQuoteApplication: `MONGODB_URI` (URI privada copiada desde Atlas con la BD ghquote), `APP_USERNAME` y `APP_PASSWORD`.
- En PowerShell, se puede iniciar con:
  ```powershell
  cd backend
  $env:MONGODB_URI="mongodb://localhost:27017/ghquote"
  $env:APP_USERNAME="willys"
  $env:APP_PASSWORD="REEMPLAZAR_CON_UNA_CONTRASENA_LARGA"
  mvn spring-boot:run
  ```
- En otra terminal:
  ```powershell
  cd frontend
  npm ci
  npm run dev
  ```
- Abrir http://localhost:5173. Vite redirige /api al puerto 8080. No necesitas configurar CORS en desarrollo.
- En Atlas, usa un usuario de base de datos con permisos restringidos a esta BD, acceso de red autorizado y TLS. No pegues credenciales en el código.

## Funcionalidades incluidas
- Inicio y cierre de sesión, contraseñas BCrypt y protección CSRF. Sin jerarquías ni permisos diferenciados; todas las cuentas acceden a lo mismo.
- Clientes: registro, edición, consulta e importación CSV UTF-8 (separador coma, columnas taxId,name,email,phone,address), validación previa, omisión de duplicados por identificación. No sobrescribe clientes existentes.
- Cotización: borrador, evento, cliente, ítems de descripción libre, cantidades, precio base, tasa decimal opcional por ítem; aplicar tasa a todos y sobrescribir individualmente.
- Java calcula la comisión por unidad, redondea al peso (HALF_UP), multiplica cantidad, calcula IVA sobre subtotal de venta y anticipo sobre total. Se rechazan tasas inválidas, se aceptan coma o punto. El frontend ofrece previsualización, el backend recalcula.
- Consecutivo inicial obligatorio, asignado mediante incremento atómico de MongoDB al emitir. No se reutiliza un número; pueden quedar saltos si falla una emisión.
- Historial con filtro, PDF comercial multipágina, estadísticas internas, desglose de comisiones, estado de cotización y auditoría.
- El PDF se genera con datos públicos de venta y copia de empresa y cliente. No incluye precios base, comisión ni usuario. Las condiciones comerciales deben ser revisadas antes de emitir.
- Comisión proyectada; una cotización aprobada permite marcarla por pagar o pagada manualmente. No se presupone cuándo se causa. El valor base es ingreso bruto, no utilidad neta.
- Ajustes de empresa y términos; invariantes de precio y tasas; todos los documentos emitidos quedan bloqueados contra edición de ítems.
- Se debe configurar IVA según la operación aplicable. 19% y 60% son sugerencias iniciales tomadas de la referencia previa, editables.

## Estructura
```
backend/src/main/java/co/ghstand/quote/
  Models.java           Documentos MongoDB
  Repositories.java     Repositorios
  QuoteCalculator.java  Motor puro de cálculo monetario
  QuoteService.java     Ciclo de borrador, emisión y estados
  SequenceService.java  Consecutivo
  PdfService.java       Documento comercial
  SecurityConfig.java   Acceso único sin roles diferenciados
  ApiController.java    API REST
frontend/src/
  main.tsx              Interfaz y flujos
  calculations.mjs      Previsualización monetaria
  styles.css            Diseño responsive
```

## Pruebas
`cd backend && mvn test` (cálculo, redondeo y confidencialidad del PDF).
`cd frontend && npm test && npm run build` (cálculo, compilación TS y build).

## Alcance y siguientes iteraciones
- MVP de una empresa, listo para desarrollar en local. No es un SaaS multiempresa todavía; no exponerlo a Internet sin revisión de seguridad, HTTPS, gestión de sesiones, backups, pruebas de integración y aislamiento por empresa.
- Sin endpoint de IA, sin subida manuscrita, ni logo exacto; integrar después de probar el núcleo con un manuscrito real y aprobar el formato PDF definitivo.
- Las cotizaciones guardan sus ítems y cliente como snapshot. Los archivos PDF se regeneran; para conservación byte a byte implementar almacenamiento de archivos/versiones. No es facturación electrónica.
- La emisión, actualización de borrador y estados están sincronizadas dentro de una única instancia de Java. Antes de escalar a varias instancias, implementar control de versiones/actualizaciones condicionales o transacciones MongoDB, e idempotencia de emisión.
- No hay pagos parciales de comisiones ni gestión de costos reales en esta primera versión; quedan para una próxima fase.
- Los usuarios son trabajadores internos (sin autorregistros). Todos disponen de acceso igual; se recomienda no compartir contraseñas. No se permite cambiar/eliminar usuarios aún.
- Probar con cotizaciones reales de GH STAND, validar numeración y política de impuestos y comisiones antes de usarlo en producción.
