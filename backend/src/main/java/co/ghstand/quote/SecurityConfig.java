package co.ghstand.quote;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.*;
import org.springframework.http.HttpStatus;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.core.userdetails.*;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.HttpStatusEntryPoint;
import org.springframework.security.web.csrf.CookieCsrfTokenRepository;
import org.springframework.security.web.csrf.CsrfTokenRequestAttributeHandler;
import static co.ghstand.quote.Models.*;

@Configuration
class SecurityConfig {
  @Bean PasswordEncoder passwordEncoder(){return new BCryptPasswordEncoder();}
  @Bean UserDetailsService userDetailsService(UserRepository users) {
    return username -> users.findByUsername(username).map(u -> org.springframework.security.core.userdetails.User.withUsername(u.username()).password(u.passwordHash()).authorities("USER").build())
      .orElseThrow(()->new UsernameNotFoundException("Usuario no encontrado"));
  }
  @Bean SecurityFilterChain security(HttpSecurity http) throws Exception {
    var handler=new CsrfTokenRequestAttributeHandler();
    http.csrf(c->c.csrfTokenRepository(CookieCsrfTokenRepository.withHttpOnlyFalse()).csrfTokenRequestHandler(handler))
      .authorizeHttpRequests(a->a.requestMatchers("/health","/api/csrf","/api/login","/","/index.html","/assets/**","/favicon.svg").permitAll().anyRequest().authenticated())
      .exceptionHandling(e->e.authenticationEntryPoint(new HttpStatusEntryPoint(HttpStatus.UNAUTHORIZED)))
      .formLogin(f->f.loginProcessingUrl("/api/login").successHandler((req,res,auth)->res.setStatus(204)).failureHandler((req,res,ex)->res.sendError(401,"Credenciales inválidas")))
      .logout(l->l.logoutUrl("/api/logout").logoutSuccessHandler((req,res,auth)->res.setStatus(204)));
    return http.build();
  }
  @Bean CommandLineRunner bootstrap(UserRepository users,PasswordEncoder encoder,
       @Value("${app.bootstrap.username:}") String username,@Value("${app.bootstrap.password:}") String password){
    return args->{if(users.count()==0){if(username.isBlank()||password.length()<12||password.length()>72||password.startsWith("CAMBIAR_")||password.startsWith("REEMPLAZAR_")) throw new IllegalStateException("Configura APP_USERNAME y APP_PASSWORD (12 caracteres mínimo) para crear la primera cuenta.");
      users.save(new Models.User(null,username.trim(),encoder.encode(password)));}};
  }
}
