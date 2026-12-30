package demo;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import static demo.Portal.check;
import static demo.Sra.require;

@Service
class Registration {
    private final JdbcTemplate db;
    private final Sra sra;

    Registration(JdbcTemplate db, Sra sra) {
        this.db = db;
        this.sra = sra;
    }

    private String available(String org) {
        var row = sra.lock(org);
        check(!Boolean.TRUE.equals(row.get("active")), "Customer group already exists.");
        check(db.queryForList("select id from registrations where org=? and status='Pending'",org).isEmpty(),
            "A registration is awaiting review.");
        return (String) row.get("signatory");
    }

    void create(String actor, String org) {
        require(Sra.STAFF.equals(actor));
        available(org);
        db.update("update organizations set active=true where id=?",org);
        sra.log(org,actor,"Created customer group");
    }

    void apply(String actor, String org, String name) {
        require(!Sra.STAFF.equals(actor));
        Sra.validateName(name);
        boolean signed = available(org).equals(actor);
        db.update("insert into registrations(org,email,name,status) values (?,?,?,?)",
            org,actor,name,signed ? "Approved" : "Pending");
        sra.log(org,actor,signed ? "Signatory matched. Registration approved" : "Registration sent for manual review");
        if (signed) activate(org,name,actor);
    }

    void decide(String actor, long id, boolean approve) {
        require(Sra.STAFF.equals(actor));
        var rows = db.queryForList("select * from registrations where id=?",id);
        check(!rows.isEmpty(),"Unknown registration.");
        var request = rows.getFirst();
        String org = (String) request.get("org");
        sra.lock(org);
        String result = approve ? "Approved" : "Rejected";
        check(db.update("update registrations set status=? where id=? and status='Pending'",result,id)==1,
            "Registration already decided.");
        if (approve) activate(org,(String) request.get("name"),(String) request.get("email"));
        sra.log(org,actor,result + " registration #" + id);
    }

    private void activate(String org, String name, String email) {
        db.update("update organizations set active=true where id=?",org);
        sra.add(org, Access.owner(name,email));
    }
}
