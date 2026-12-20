# GH Quote 1.1 en Railway

## Repositorio

Usa el contenido de esta carpeta en la raíz del repositorio. Allí deben aparecer juntos railway.json, railpack.json, railway-build.sh, pom.xml, backend y frontend. Al actualizar un repositorio anterior, retira el Dockerfile de la raíz. Railway da prioridad al Dockerfile si lo encuentra. No subas .env, clientes, archivos de trabajo ni claves. No necesitas subir un JAR.

Crea un único servicio desde GitHub, con la raíz del proyecto como directorio de trabajo. Si reutilizas un servicio anterior, elimina cualquier comando manual de compilación o inicio que contradiga el del repositorio. El archivo railway.json configura el arranque y la comprobación de disponibilidad. Railpack usa Java 21 y Node 22 para compilar React y empaquetarlo dentro de Spring Boot. La interfaz consume la API en el mismo dominio.

## Variables privadas del servicio

Copia los valores anteriores en Variables. Si usas Raw Editor no copies el archivo .env entero. Usa los valores reales en lugar de marcadores.

- MONGODB_URI contiene la URI completa de Atlas con un usuario autorizado para la base.
- MONGODB_DATABASE debe coincidir con el nombre actual. Si no se indica, la aplicación usa ghquote.
- OPENAI_API_KEY es la clave que ya usas para escaneo y traducción.
- OPENAI_MODEL es el modelo que ya te funciona. Si lo omites, se conserva el valor predeterminado de la versión 1.1.
- APP_USERNAME y APP_PASSWORD sirven para crear el primer usuario solo si no hay usuarios. Usa una contraseña privada de 12 a 72 caracteres. No cambian las cuentas existentes.

Railway proporciona PORT. No hace falta establecer GH_BIND, COOKIE_SECURE ni variables VITE. El comando de inicio fuerza la escucha externa y la cookie de sesión segura. El dominio de acceso requiere HTTPS.

## Conexión y revisión

Antes de ponerlo en producción, respalda Atlas y permite la salida del servicio en la lista de acceso de red del proyecto Atlas. Una IP saliente fija requiere un plan compatible en Railway. No confundir la dirección de salida con el dominio público de la aplicación. Evita dejar abierta la base a todas las direcciones.

Aplica los cambios. En Settings → Networking utiliza Generate Domain si el servicio todavía no tiene dominio. Comprueba /health, entra con la cuenta habitual y verifica clientes e historial antes de emitir. Haz una prueba con una cotización conocida y abre PDF borrador. Si el historial aparece vacío, comprueba la URI y MONGODB_DATABASE antes de configurar el contador. Usa una sola réplica porque las sesiones residen en memoria. Un reinicio puede requerir volver a iniciar sesión.

## Diagnóstico

- Si el registro indica Dockerfile, revisa el directorio raíz y la rama conectada.
- Si no aparece el modelo o falla una lectura, comprueba las variables de OpenAI y el acceso al modelo. La API puede generar cargos.
- Si el arranque se detiene conectando a MongoDB, revisa la URI, los permisos de base y la lista de redes de Atlas.
- Nunca pegues claves ni registros con credenciales en GitHub.
