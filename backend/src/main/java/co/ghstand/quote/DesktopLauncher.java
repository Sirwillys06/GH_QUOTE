package co.ghstand.quote;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.boot.web.servlet.context.ServletWebServerApplicationContext;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;
@Component
class DesktopLauncher {
 @EventListener(ApplicationReadyEvent.class)
 void open(ApplicationReadyEvent event){
   if(!(event.getApplicationContext() instanceof ServletWebServerApplicationContext ctx))return;
   String url="http://127.0.0.1:"+ctx.getWebServer().getPort()+"/";
   System.out.println("GH Quote 1.1 · "+url);
   if(!Boolean.parseBoolean(System.getProperty("gh.open","false"))||!System.getProperty("os.name","").startsWith("Windows"))return;
   try{new ProcessBuilder("rundll32.exe","url.dll,FileProtocolHandler",url).start();}
   catch(java.io.IOException e){System.out.println("Abre la dirección anterior en el navegador.");}
 }
}
