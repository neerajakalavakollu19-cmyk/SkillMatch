package com.skillmatch;

import java.nio.charset.StandardCharsets;
import java.security.*;
import java.time.*;
import java.util.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import static com.skillmatch.ApiErrors.*;
import static com.skillmatch.Values.*;

@Service
class AuthService {
    private final Accounts accounts;
    private final Profiles profiles;
    private final AccountTokens tokens;
    private final PasswordEncoder passwords;
    private final JwtEncoder jwt;
    private final JavaMailSender mail;
    private final String baseUrl;
    private final boolean demoMail;
    private final String sender;
    private final SecureRandom random = new SecureRandom();
    private final String dummyPassword;

    AuthService(Accounts accounts, Profiles profiles, AccountTokens tokens, PasswordEncoder passwords, JwtEncoder jwt,
                JavaMailSender mail, @Value("${app.base-url}") String baseUrl, @Value("${app.demo-mail}") boolean demoMail,
                @Value("${app.smtp-from}") String sender) {
        this.accounts=accounts;
        this.profiles=profiles;
        this.tokens=tokens;
        this.passwords=passwords;
        this.jwt=jwt;
        this.mail=mail;
        this.baseUrl=baseUrl.replaceFirst("/+$","");
        this.demoMail=demoMail;
        this.sender=sender;
        this.dummyPassword=passwords.encode(UUID.randomUUID().toString());
    }

    @Transactional
    Map<String,Object> register(Role role, Map<String,Object> input) {
        String email = email(input);
        if (accounts.findByEmail(email).isPresent()) throw conflict("An account already uses that email.");
        Account user = new Account();
        user.name=text(input,"name",120,true);
        user.email=email;
        user.password=passwords.encode(password(input));
        user.role=role;
        accounts.save(user);
        if (role==Role.CANDIDATE) {
            Profile profile = new Profile();
            profile.owner=user;
            profiles.save(profile);
        }
        return deliver(user,"VERIFY");
    }

    Map<String,Object> login(Map<String,Object> input) {
        Account user = accounts.findByEmail(email(input)).orElse(null);
        Object supplied=input.get("password");
        String raw=supplied instanceof String value && value.getBytes(StandardCharsets.UTF_8).length<=72?value:"";
        boolean valid = passwords.matches(raw,user==null?dummyPassword:user.password);
        if (user==null || !valid || !user.enabled) throw forbidden("The credentials are invalid or the account is disabled.");
        return view("token",SecurityConfig.issue(jwt,user),"user",accountView(user));
    }

    @Transactional
    Map<String,Object> forgot(Map<String,Object> input) {
        return accounts.findByEmail(email(input)).filter(a -> a.enabled)
            .map(a -> deliver(a,"RESET")).orElseGet(() -> view("message","If the account is available, a reset link will be sent."));
    }

    @Transactional
    Map<String,Object> resend(Account user) {
        return user.verified ? view("message","Your email is already verified.") : deliver(user,"VERIFY");
    }

    @Transactional
    void consume(String purpose, Map<String,Object> input) {
        AccountToken token = tokens.findByDigest(digest(text(input,"token",100,true)))
            .filter(t -> t.purpose.equals(purpose) && !t.consumed && t.expires.isAfter(Instant.now()))
            .orElseThrow(() -> bad("The link is invalid or expired."));
        Account user=accounts.lock(token.owner.id).orElseThrow(ApiErrors::absent);
        if (!user.enabled) throw forbidden("This account is disabled.");
        if (purpose.equals("VERIFY")) user.verified=true;
        else {
            user.password=passwords.encode(password(input));
            user.tokenVersion++;
        }
        token.consumed=true;
    }

    @Transactional
    void logout(Account user) {
        accounts.lock(user.id).orElseThrow(ApiErrors::absent).tokenVersion++;
    }

    static Map<String,Object> accountView(Account user) {
        return view("id",user.id,"name",user.name,"email",user.email,"role",user.role,"verified",user.verified,
            "enabled",user.enabled,"created",user.created);
    }

    private Map<String,Object> deliver(Account user,String purpose) {
        byte[] bytes = new byte[32];
        random.nextBytes(bytes);
        String raw=Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
        AccountToken token=new AccountToken();
        token.owner=user;
        token.digest=digest(raw);
        token.purpose=purpose;
        boolean verify=purpose.equals("VERIFY");
        token.expires=Instant.now().plus(verify?Duration.ofDays(1):Duration.ofMinutes(30));
        tokens.save(token);
        String link=baseUrl+(verify?"/verify":"/reset-password")+"?token="+raw;
        String message=verify?"Check your email for the verification link.":"If the account is available, a reset link will be sent.";
        if (demoMail) return view("message",message,"demoLink",link);
        SimpleMailMessage email=new SimpleMailMessage();
        email.setFrom(sender);
        email.setTo(user.email);
        email.setSubject(verify?"Verify your SkillMatch email":"Reset your SkillMatch password");
        email.setText(link);
        try { mail.send(email); }
        catch (org.springframework.mail.MailException ex) {
            throw new org.springframework.web.server.ResponseStatusException(org.springframework.http.HttpStatus.SERVICE_UNAVAILABLE,"Email delivery is unavailable.");
        }
        return view("message",message);
    }

    static String email(Map<String,Object> input) {
        String result=text(input,"email",254,true).toLowerCase(Locale.ROOT);
        if (!result.matches("[^\\s@]+@[^\\s@.]+(?:\\.[^\\s@.]+)+")) throw bad("Enter a valid email address.");
        return result;
    }

    static String password(Map<String,Object> input) {
        Object raw=input.get("password");
        if (!(raw instanceof String value) || value.isBlank() || value.length()<10 || value.getBytes(StandardCharsets.UTF_8).length>72)
            throw bad("Use a password of at least 10 characters and no more than 72 UTF-8 bytes.");
        return value;
    }

    private static String digest(String token) {
        try { return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(token.getBytes(StandardCharsets.UTF_8))); }
        catch (NoSuchAlgorithmException ex) { throw new IllegalStateException(ex); }
    }

    @Bean ApplicationRunner admin(@Value("${app.admin.email}") String email, @Value("${app.admin.password}") String password) {
        return args -> {
            if (email.isBlank() && password.isBlank()) return;
            String normalized=email(view("email",email));
            if (accounts.findByEmail(normalized).isPresent()) return;
            Account user=new Account();
            user.email=normalized;
            user.name="Platform Administrator";
            user.password=passwords.encode(password(view("password",password)));
            user.role=Role.ADMIN;
            user.verified=true;
            accounts.save(user);
        };
    }
}
