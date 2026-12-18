# Verificación de la versión 0.1.0
- Frontend: compilación TypeScript y Vite completada.
- Java: compilación y empaquetado Spring Boot completados (en el entorno de construcción se usó source/target 21 por ausencia de ct.sym; en un JDK 21 completo basta mvn test).
- Cinco pruebas JUnit: comisión, IVA y anticipo, comisión vacía e individual, tasas inválidas, redondeo por unidad y PDF sin información confidencial. Todas pasaron.
- Tres pruebas Node: cálculo, tasa inválida, comisión cero y redondeo. Todas pasaron.
- Prueba visual de navegador con API simulada: dashboard, apertura de editor, selección del cliente, edición de cantidad y precio, aplicación masiva de tasa y eliminación. Resultados: 1.309.000 y 1.190.000 COP. Las imágenes de esta carpeta corresponden a datos ficticios.
- No fue posible ejecutar el flujo de persistencia real: MongoDB no pudo iniciarse en el entorno de pruebas (restricción del sistema). Por tanto, login con base real, CSV, persistencia, emisión y carga del PDF vía HTTP quedan por validar en Docker o Atlas.
- No se ha desplegado el proyecto, ni usado la base de datos de GH STAND.
