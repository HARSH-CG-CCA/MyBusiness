package demo;

import java.time.*;
import java.util.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import static demo.Portal.check;
import static demo.Sra.require;

@Service
class Invitations {
    private final JdbcTemplate db;
    private final Sra sra;

    Invitations(JdbcTemplate db, Sra sra) {
        this.db = db;
        this.sra = sra;
    }

    static long expiry() { return Instant.now().plus(Duration.ofDays(7)).toEpochMilli(); }

    List<Map<String,Object>> list(String field, String key) {
        String filter = switch (field) {
            case "email" -> "email=?";
            case "org" -> "org=?";
            default -> throw new IllegalArgumentException("Unsupported invitation filter");
        };
        var rows = db.queryForList("select i.*,o.name as company from invitations i join organizations o on o.id=i.org where i." + filter + " order by i.id desc",key);
        for (var row : rows) {
            if ("Pending".equals(row.get("status")) && (long) row.get("expires") <= System.currentTimeMillis())
                row.put("status","Expired");
        }
        return rows;
    }

    void send(String actor, String org, Access user) {
        var authority = sra.authority(actor,org);
        sra.validate(authority,user);
        if (user.owner()) {
            require(Sra.STAFF.equals(actor) && user.equals(Access.owner(user.name(),user.email())));
            check(db.queryForList("select id from profiles where org=? and roles='Superuser'",org).isEmpty(),
                "An owner already exists. Use superuser transfer.");
        }
        check(db.queryForList("select id from profiles where org=? and email=?",org,user.email()).isEmpty(),
            "This user already has access.");
        check(db.queryForList("""
            select id from invitations where org=? and status='Pending' and expires>?
            and (email=? or (roles='Superuser' and ?='Superuser'))
            """,org,System.currentTimeMillis(),user.email(),user.csv(user.roles())).isEmpty(), "Invitation already pending.");
        db.update("""
            insert into invitations(org,email,name,roles,sites,products,apps,status,expires)
            values (?,?,?,?,?,?,?,'Pending',?)
            """,org,user.email(),user.name(),user.csv(user.roles()),user.csv(user.sites()),
            user.csv(user.products()),user.csv(user.apps()),expiry());
        sra.log(org,actor,"Invited " + user.email());
    }

    private Access pending(String org, long id) {
        var rows = db.queryForList("select * from invitations where org=? and id=? and status='Pending'",org,id);
        check(!rows.isEmpty(),"Invitation is no longer pending.");
        check((long) rows.getFirst().get("expires") > System.currentTimeMillis(),"Expired. Contact your group administrator.");
        return Access.from(rows.getFirst());
    }

    void accept(String actor, long id) {
        var groups = db.queryForList("select org from invitations where id=? and email=?",String.class,id,actor);
        require(!groups.isEmpty());
        String org = groups.getFirst();
        sra.lock(org);
        var user = pending(org,id);
        sra.add(org,user);
        db.update("update invitations set status='Accepted' where id=?",id);
        sra.log(org,actor,"Accepted invitation");
    }

    void cancel(String actor, String org, long id) {
        var authority = sra.authority(actor,org);
        var user = pending(org,id);
        require(authority.covers(user));
        db.update("update invitations set status='Cancelled' where id=?",id);
        sra.log(org,actor,"Cancelled invitation for " + user.email());
    }
}
