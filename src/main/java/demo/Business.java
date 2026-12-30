package demo;

import java.util.*;
import jakarta.servlet.http.HttpSession;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import static demo.Portal.*;
import static demo.Sra.require;

@RestController
@RequestMapping("/api/groups/{org}/business")
@Transactional
class Business {
    private final JdbcTemplate db;
    private final Sra sra;

    Business(JdbcTemplate db, Sra sra) {
        this.db = db;
        this.sra = sra;
    }

    record Plan(String product, String name, int amount) {}
    record Purchase(String site, String plan) {}
    record Transition(String status) {}
    private static final List<Plan> PLANS = List.of(
        new Plan("Mobile","Business Mobile 50 GB",349),
        new Plan("Mobile","Business Mobile Unlimited",499),
        new Plan("Broadband","Office Fiber 1000",1090));

    static Map<String,List<String>> permissions(String actor, Access user) {
        Map<String,List<String>> result = new LinkedHashMap<>();
        if (Sra.STAFF.equals(actor)) return result;
        for (String app : user.apps()) {
            var actions = new ArrayList<String>();
            if (user.owner() || user.roles().contains("Viewer")) actions.add("read");
            if (app.equals("Billing") && (user.owner() || user.roles().contains("Finance"))) actions.add("download");
            if (app.equals("Orders") && (user.owner() || user.roles().contains("Purchaser"))) actions.add("purchase");
            if (app.equals("Subscriptions") && user.owner()) actions.add("manage");
            if (!actions.isEmpty()) {
                if (!actions.contains("read")) actions.add("read");
                result.put(app,actions);
            }
        }
        return result;
    }

    private Access authorize(String actor, String org, String app, String action) {
        var user = sra.authority(actor,org);
        require(permissions(actor,user).getOrDefault(app,List.of()).contains(action));
        return user;
    }

    private boolean visible(Access user, Map<String,Object> row) {
        return user.sites().contains(row.get("site")) && user.products().contains(row.get("product"));
    }

    private Map<String,Object> record(Access user, String org, String app, long id) {
        var rows = db.queryForList("select * from business_records where org=? and app=? and id=?",org,app,id);
        require(!rows.isEmpty() && visible(user,rows.getFirst()));
        return rows.getFirst();
    }

    @GetMapping("/{app}")
    Map<String,Object> list(HttpSession session, @PathVariable String org, @PathVariable String app) {
        var user = authorize(actor(session),org,app,"read");
        var rows = db.queryForList("select * from business_records where org=? and app=? order by id desc",org,app);
        var plans = permissions(actor(session),user).get(app).contains("purchase")
            ? PLANS.stream().filter(p -> user.products().contains(p.product())).toList() : List.of();
        return Map.of("records",rows.stream().filter(r -> visible(user,r)).toList(),"plans",plans);
    }

    @PostMapping("/Orders")
    void order(HttpSession session, @PathVariable String org, @RequestBody Purchase request) {
        String actor = actor(session);
        var user = authorize(actor,org,"Orders","purchase");
        var plan = PLANS.stream().filter(p -> p.name().equals(request.plan())).findFirst();
        check(plan.isPresent() && request.site()!=null,"Select a valid plan and site.");
        var item = plan.get();
        require(user.sites().contains(request.site()) && user.products().contains(item.product()));
        db.update("""
            insert into business_records(org,app,site,product,description,amount,status)
            values (?,'Orders',?,?,?,?,'Submitted')
            """,org,request.site(),item.product(),item.name(),item.amount());
        sra.log(org,actor,"Ordered " + item.name() + " in " + request.site());
    }

    @PutMapping("/{app}/{id}")
    void update(HttpSession session, @PathVariable String org, @PathVariable String app,
                @PathVariable long id, @RequestBody Transition request) {
        String actor = actor(session);
        boolean order = app.equals("Orders");
        var user = authorize(actor,org,app,order?"purchase":"manage");
        var row = record(user,org,app,id);
        String current = (String) row.get("status");
        boolean allowed = order ? current.equals("Submitted") && "Cancelled".equals(request.status())
            : current.equals("Active") && "Paused".equals(request.status())
                || current.equals("Paused") && "Active".equals(request.status());
        check(allowed,"Status changed or operation not allowed. Refresh the page.");
        db.update("update business_records set status=? where id=?",request.status(),id);
        sra.log(org,actor,app+" #"+id+": "+request.status());
    }

    @GetMapping("/Billing/{id}/download")
    ResponseEntity<String> invoice(HttpSession session, @PathVariable String org, @PathVariable long id) {
        String actor = actor(session);
        var user = authorize(actor,org,"Billing","download");
        var row = record(user,org,"Billing",id);
        sra.log(org,actor,"Downloaded invoice #"+id);
        return ResponseEntity.ok().header("Content-Disposition","attachment; filename=invoice-"+id+".txt")
            .header("Cache-Control","no-store").body("""
                MyBusiness | Demo invoice #%d
                Organization: %s
                Issued: %s
                Site: %s
                Service: %s - %s
                Total: %s SEK
                Status: %s
                """.formatted(id,org,row.get("created"),row.get("site"),row.get("product"),
                    row.get("description"),row.get("amount"),row.get("status")));
    }
}
