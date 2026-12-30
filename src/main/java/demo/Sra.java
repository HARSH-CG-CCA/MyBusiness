package demo;

import java.util.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;
import static org.springframework.http.HttpStatus.*;
import static demo.Portal.check;

record Access(String name, String email, List<String> roles, List<String> sites,
              List<String> products, List<String> apps) {
    static List<String> values(Map<String,Object> row, String key) {
        return List.of(row.get(key).toString().split(","));
    }

    static Access from(Map<String,Object> row) {
        return new Access((String) row.get("name"), (String) row.get("email"), values(row,"roles"),
            values(row,"sites"), values(row,"products"), values(row,"apps"));
    }

    static Access owner(String name, String email) {
        return new Access(name, email, List.of("Superuser"), List.of("Stockholm","Gothenburg"),
            List.of("Mobile","Broadband"), List.of("Billing","Orders","Subscriptions"));
    }

    boolean owner() { return roles.contains("Superuser"); }
    boolean manager() { return owner() || roles.contains("Administrator"); }

    boolean covers(Access target) {
        return owner() || (manager() && !target.manager() && sites.containsAll(target.sites)
            && products.containsAll(target.products) && apps.containsAll(target.apps));
    }

    String csv(List<String> items) { return String.join(",", items); }
}

@Service
class Sra {
    static final String STAFF = "staff@example.test";
    static final Map<String,String> ROLES = Map.of(
        "Superuser","Full group control, including transfer of ownership",
        "Administrator","Manage non-admin users within assigned scope",
        "Finance","View and download invoices in Billing",
        "Purchaser","Place orders in Orders",
        "Viewer","Read assigned services without making changes");
    private final JdbcTemplate db;

    Sra(JdbcTemplate db) { this.db = db; }

    static String email(String value) {
        check(value != null && value.length() <= 254 && value.matches("[^\\s@]+@[^\\s@]+\\.[^\\s@]+"), "Enter a valid email.");
        return value.toLowerCase(Locale.ROOT);
    }

    static void validateName(String name) {
        check(name != null && !name.isBlank() && name.length() <= 100, "Enter a name up to 100 characters.");
    }

    static void require(boolean allowed) {
        if (!allowed) throw new ResponseStatusException(FORBIDDEN, "You do not have authority for this group, role or scope.");
    }

    Map<String,Object> lock(String org) {
        var rows = db.queryForList("select * from organizations where id=? for update", org);
        check(!rows.isEmpty(), "Select a listed organization.");
        return rows.getFirst();
    }

    Access authority(String actor, String org) {
        require(Boolean.TRUE.equals(lock(org).get("active")));
        if (STAFF.equals(actor)) return Access.owner("Internal admin", actor);
        var rows = db.queryForList("select * from profiles where org=? and email=?", org, actor);
        require(!rows.isEmpty());
        return Access.from(rows.getFirst());
    }

    private void selection(List<String> values) {
        check(values != null && !values.isEmpty()
            && values.stream().allMatch(Objects::nonNull) && new HashSet<>(values).size() == values.size(),
            "Select at least one unique option in each section.");
    }

    void validate(Access authority, Access target) {
        validateName(target.name());
        check(email(target.email()).equals(target.email()) && !STAFF.equals(target.email()), "Use a lowercase customer email.");
        selection(target.roles());
        selection(target.sites());
        selection(target.products());
        selection(target.apps());
        check(ROLES.keySet().containsAll(target.roles()), "Unknown role.");
        var all = Access.owner(target.name(), target.email());
        check(all.sites().containsAll(target.sites()) && all.apps().containsAll(target.apps())
            && all.products().containsAll(target.products()), "Unknown access scope.");
        require(authority.covers(target));
        check(!target.roles().contains("Finance") || target.apps().contains("Billing"), "Finance requires Billing.");
        check(!target.roles().contains("Purchaser") || target.apps().contains("Orders"), "Purchaser requires Orders.");
    }

    void add(String org, Access user) {
        db.update("insert into profiles(org,email,name,roles,sites,products,apps) values (?,?,?,?,?,?,?)",
            org,user.email(),user.name(),user.csv(user.roles()),user.csv(user.sites()),user.csv(user.products()),user.csv(user.apps()));
    }

    private Access target(String org, long id, Access authority) {
        var rows = db.queryForList("select * from profiles where org=? and id=?", org,id);
        require(!rows.isEmpty());
        var user = Access.from(rows.getFirst());
        require(authority.covers(user) && !user.owner());
        return user;
    }

    void change(String actor, String org, long id, Access next) {
        var authority = authority(actor, org);
        var user = target(org,id,authority);
        if (next == null) {
            db.update("delete from profiles where id=?",id);
            log(org,actor,"Removed " + user.email());
        } else {
            validate(authority,next);
            require(!next.owner() && user.email().equals(next.email()) && user.name().equals(next.name()));
            db.update("update profiles set roles=?,sites=?,products=?,apps=? where id=?",
                next.csv(next.roles()),next.csv(next.sites()),next.csv(next.products()),next.csv(next.apps()),id);
            log(org,actor,"Updated access for " + user.email());
        }
    }

    void transfer(String actor, String org, long id) {
        var authority = authority(actor,org);
        require(authority.owner() && !STAFF.equals(actor));
        var user = target(org,id,authority);
        db.update("update profiles set roles='Administrator' where org=? and email=?",org,actor);
        db.update("delete from profiles where id=?",id);
        add(org, Access.owner(user.name(),user.email()));
        log(org,actor,"Transferred superuser to " + user.email());
    }

    void log(String org, String actor, String detail) {
        db.update("insert into events(org,actor,detail) values (?,?,?)",org,actor,detail);
    }
}
