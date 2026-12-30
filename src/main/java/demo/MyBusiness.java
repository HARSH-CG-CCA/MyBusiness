package demo;

import java.util.*;
import jakarta.servlet.http.HttpSession;
import org.springframework.boot.*;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import static org.springframework.http.HttpStatus.*;

@SpringBootApplication
public class MyBusiness implements CommandLineRunner {
    public static void main(String[] args) {
        SpringApplication.run(MyBusiness.class, args);
    }

    private final JdbcTemplate db;
    private final DemoData data;
    MyBusiness(JdbcTemplate db, DemoData data) { this.db = db; this.data = data; }

    @Transactional
    public void run(String... args) throws java.io.IOException {
        if (db.queryForObject("select count(*) from organizations", Long.class) == 0) seed();
        var samples = new org.springframework.core.io.ClassPathResource("services.sql");
        db.update(samples.getContentAsString(java.nio.charset.StandardCharsets.UTF_8));
        data.install();
    }

    private void seed() {
        db.update("""
            insert into organizations(id,name,signatory,active) values
            ('556100-0101','Nordic Studio AB','elin@example.test',true),
            ('556100-0102','Fjord Logistics AB','kai@example.test',true),
            ('556100-0103','Birch & Co AB','alex@example.test',false),
            ('556100-0104','Mora Works AB','nora@example.test',false),
            ('556100-0105','Viken Labs AB','leo@example.test',false)
            """);
        db.update("""
            insert into profiles(org,email,name,roles,sites,products,apps) values
            ('556100-0101','elin@example.test','Elin Lind','Superuser','Stockholm,Gothenburg','Mobile,Broadband','Billing,Orders,Subscriptions'),
            ('556100-0101','oskar@example.test','Oskar Berg','Administrator','Stockholm','Mobile','Orders,Subscriptions'),
            ('556100-0101','maya@example.test','Maya Shah','Finance','Gothenburg','Broadband','Billing'),
            ('556100-0101','lars@example.test','Lars Holm','Viewer','Stockholm','Mobile','Subscriptions'),
            ('556100-0101','sara@example.test','Sara Ek','Purchaser,Viewer','Stockholm,Gothenburg','Mobile','Orders,Subscriptions'),
            ('556100-0102','kai@example.test','Kai Dahl','Superuser','Stockholm,Gothenburg','Mobile,Broadband','Billing,Orders,Subscriptions')
            """);
        db.update("""
            insert into invitations(org,email,name,roles,sites,products,apps,status,expires)
            values ('556100-0101','ida@example.test','Ida Ny','Finance','Stockholm','Mobile','Billing','Pending',?)
            """, Invitations.expiry());
    }
}

@RestController
@RequestMapping("/api")
@Transactional
class Portal {
    private final Sra sra;
    private final Invitations invites;
    private final Registration registration;
    private final JdbcTemplate db;

    Portal(Sra sra, Invitations invites, Registration registration, JdbcTemplate db) {
        this.sra = sra;
        this.invites = invites;
        this.registration = registration;
        this.db = db;
    }

    record Login(String email, boolean verified) {}
    record Applicant(String org, String name) {}
    record Decision(boolean approve) {}

    static void check(boolean valid, String message) {
        if (!valid) throw new ResponseStatusException(BAD_REQUEST, message);
    }

    static String actor(HttpSession session) {
        var email = (String) session.getAttribute("actor");
        if (email == null) throw new ResponseStatusException(UNAUTHORIZED, "Sign in with demo BankID.");
        return email;
    }

    @PostMapping("/session")
    void login(HttpSession session, @RequestBody Login login) {
        session.removeAttribute("actor");
        check(login.verified(), "BankID simulation cancelled. Try signing in again.");
        session.setAttribute("actor", Sra.email(login.email()));
    }

    @DeleteMapping("/session")
    void logout(HttpSession session) { session.invalidate(); }

    @GetMapping("/session")
    boolean signedIn(HttpSession session) { return session.getAttribute("actor") != null; }

    @GetMapping("/workspace")
    Map<String,Object> workspace(HttpSession session) {
        String actor = actor(session);
        boolean staff = Sra.STAFF.equals(actor);
        var groups = staff ? db.queryForList("select id,name from organizations where active order by name")
            : db.queryForList("""
                select o.id,o.name from organizations o join profiles p on p.org=o.id
                where o.active and p.email=? order by o.name
                """, actor);
        return Map.of("actor", actor, "staff", staff, "groups", groups,
            "directory", db.queryForList("select id,name from organizations where not active order by name"),
            "applications", staff ? db.queryForList("select r.*,o.name as company from registrations r join organizations o on o.id=r.org order by r.id desc")
                : db.queryForList("select r.*,o.name as company from registrations r join organizations o on o.id=r.org where r.email=? order by r.id desc", actor),
            "inbox", invites.list("email", actor),
            "roles", Sra.ROLES);
    }

    @GetMapping("/groups/{org}")
    Map<String,Object> group(HttpSession session, @PathVariable String org) {
        String actor = actor(session);
        var authority = sra.authority(actor, org);
        var people = db.queryForList("select * from profiles where org=? order by id", org).stream()
            .filter(p -> actor.equals(p.get("email")) || authority.covers(Access.from(p))).toList();
        var pending = invites.list("org", org).stream()
            .filter(p -> authority.covers(Access.from(p))).toList();
        return Map.of("people", people, "invitations", pending, "authority", authority,
            "permissions", Business.permissions(actor,authority),
            "events", authority.owner() ? db.queryForList("select * from events where org=? order by id desc limit 50", org) : List.of());
    }

    @PostMapping("/groups")
    void create(HttpSession session, @RequestBody Applicant input) {
        registration.create(actor(session), input.org());
    }

    @PostMapping("/registrations")
    void apply(HttpSession session, @RequestBody Applicant input) {
        registration.apply(actor(session), input.org(), input.name());
    }

    @PostMapping("/registrations/{id}/decision")
    void decide(HttpSession session, @PathVariable long id, @RequestBody Decision input) {
        registration.decide(actor(session), id, input.approve());
    }

    @PostMapping("/groups/{org}/invitations")
    void invite(HttpSession session, @PathVariable String org, @RequestBody Access access) {
        invites.send(actor(session), org, access);
    }

    @PostMapping("/invitations/{id}/accept")
    void accept(HttpSession session, @PathVariable long id) {
        invites.accept(actor(session), id);
    }

    @DeleteMapping("/groups/{org}/invitations/{id}")
    void cancel(HttpSession session, @PathVariable String org, @PathVariable long id) {
        invites.cancel(actor(session), org, id);
    }

    @PutMapping("/groups/{org}/profiles/{id}")
    void edit(HttpSession session, @PathVariable String org, @PathVariable long id, @RequestBody Access access) {
        sra.change(actor(session), org, id, access);
    }

    @DeleteMapping("/groups/{org}/profiles/{id}")
    void remove(HttpSession session, @PathVariable String org, @PathVariable long id) {
        sra.change(actor(session), org, id, null);
    }

    @PostMapping("/groups/{org}/profiles/{id}/transfer")
    void transfer(HttpSession session, @PathVariable String org, @PathVariable long id) {
        sra.transfer(actor(session), org, id);
    }
}
