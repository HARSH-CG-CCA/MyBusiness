package demo;

import java.sql.Timestamp;
import java.time.*;
import java.util.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

@Component
class DemoData {
    private static final String[] COMPANIES = {
        "Aurora Design", "Baltic Shipping", "Copper Field", "Dala Engineering", "Eastlake Hotels",
        "Frost Retail", "Granite Works", "Harbor Media", "Iris Consulting", "Juniper Systems",
        "Krona Textiles", "Linden Construction", "Meadow Foods", "Northstar Freight", "Oakline Energy",
        "Polar Travel", "Quartz Analytics", "Riverbank Press", "Solvik Properties", "Timber Cloud"
    };
    private static final String[] FIRST = {"Ada","Nils","Vera","Linus","Fatima","Axel","Sofia","Joel","Lina","Milo",
        "Alva","Arun","Lea","Otto","Elsa","Elias","Selma","Sam","Mei","Amir","Tove","Johan","Nadia","Erik","Liv"};
    private static final String[] LAST = {"Berg","Lund","West","Holm","Ek","Chen","Shah","Strand","Dahl","Kim"};
    private final JdbcTemplate db;
    private final boolean enabled;

    DemoData(JdbcTemplate db, @Value("${demo.samples}") boolean enabled) {
        this.db = db;
        this.enabled = enabled;
    }

    // Runs in the startup transaction. The marker prevents restoring deleted users on restart.
    void install() {
        if (!enabled || !db.queryForList("select batch from sample_batches where batch='uc4-v1'").isEmpty()) return;
        db.update("insert into sample_batches(batch) values ('uc4-v1')");
        var profiles = new ArrayList<Object[]>();
        var invitations = new ArrayList<Object[]>();
        var services = new ArrayList<Object[]>();
        var events = new ArrayList<Object[]>();
        var now = Instant.now();
        for (int n=1; n<=COMPANIES.length; n++) {
            String org = "559200-10%02d".formatted(n);
            String domain = "@company%02d.example.test".formatted(n);
            String owner = "owner"+domain;
            db.update("insert into organizations(id,name,signatory,active) values (?,?,?,true)",
                org,COMPANIES[n-1]+" AB",owner);
            String signatory = FIRST[n]+" "+LAST[n%10];
            db.update("insert into registrations(org,email,name,status) values (?,?,?,'Approved')",org,owner,signatory);
            profiles.add(new Object[]{org,owner,signatory,"Superuser","Stockholm,Gothenburg","Mobile,Broadband","Billing,Orders,Subscriptions"});
            events.add(new Object[]{org,owner,"Company registration approved",ago(now,180)});
            for (int i=1;i<25;i++) {
                String name = FIRST[(n+i)%25]+" "+LAST[(n+i*3)%10];
                String email = "user"+i+domain;
                String site = i%2==0?"Stockholm":"Gothenburg";
                String product = i%4<2?"Mobile":"Broadband";
                String role = switch(i%6) {
                    case 1 -> "Administrator";
                    case 2 -> "Finance";
                    case 3 -> "Purchaser";
                    case 4 -> "Purchaser,Viewer";
                    default -> "Viewer";
                };
                String apps = switch(role) {
                    case "Administrator","Purchaser,Viewer" -> "Orders,Subscriptions";
                    case "Finance" -> "Billing";
                    case "Purchaser" -> "Orders";
                    default -> "Subscriptions";
                };
                if (i==24) {
                    name = "Robin Nord";
                    email = "robin@example.test";
                    role = n%2==0?"Finance":"Viewer";
                    apps = n%2==0?"Billing":"Subscriptions";
                }
                profiles.add(new Object[]{org,email,name,role,site,product,apps});
                events.add(new Object[]{org,email,"Accepted invitation",ago(now,150-i*4)});
                if (i<=4) invitations.add(new Object[]{org,email,name,role,site,product,apps,"Accepted",ago(now,143-i*4).getTime()});
            }
            for (int i=1;i<=6;i++) {
                String status = i<=3?"Pending":i<=5?"Expired":"Cancelled";
                String email = "invite"+i+domain;
                int days = i<=3?i:12;
                invitations.add(new Object[]{org,email,FIRST[(i+n)%25]+" Moss","Viewer","Stockholm","Mobile",
                    "Subscriptions",status,ago(now,days-7).getTime()});
                events.add(new Object[]{org,owner,"Invited "+email,ago(now,days)});
                if (i==6) events.add(new Object[]{org,owner,"Cancelled invitation for "+email,ago(now,10)});
            }
            for (int i=0;i<150;i++) {
                int sequence = i/3;
                String site = sequence%2==0?"Stockholm":"Gothenburg";
                boolean mobile = sequence%4<2;
                String product = mobile?"Mobile":"Broadband";
                String plan = mobile?"Business Mobile 50 GB":"Office Fiber 1000";
                String app = switch(i%3) {case 0 -> "Subscriptions"; case 1 -> "Billing"; default -> "Orders";};
                String status = switch(app) {
                    case "Subscriptions" -> sequence%7==0?"Paused":"Active";
                    case "Billing" -> sequence>=42?"Open":"Paid";
                    default -> sequence>=45?"Submitted":sequence%9==0?"Cancelled":"Completed";
                };
                services.add(new Object[]{org,app,site,product,plan+" / Unit "+(sequence+1),mobile?349:1090,status,ago(now,148-sequence*3)});
            }
        }
        db.batchUpdate("insert into profiles(org,email,name,roles,sites,products,apps) values (?,?,?,?,?,?,?)",profiles);
        db.batchUpdate("insert into invitations(org,email,name,roles,sites,products,apps,status,expires) values (?,?,?,?,?,?,?,?,?)",invitations);
        db.batchUpdate("insert into business_records(org,app,site,product,description,amount,status,created) values (?,?,?,?,?,?,?,?)",services);
        db.batchUpdate("insert into events(org,actor,detail,created) values (?,?,?,?)",events);
        db.update("""
            insert into registrations(org,email,name,status)
            select id,?, ?, ? from organizations where id=? and not active
            and not exists(select 1 from registrations where org=?)
            ""","review@example.test","Eva Strand","Pending","556100-0105","556100-0105");
        db.update("""
            insert into registrations(org,email,name,status)
            select id,'declined@example.test','Jon Elm','Rejected' from organizations
            where id='556100-0104' and not active and not exists(select 1 from registrations where org='556100-0104')
            """);
    }

    private Timestamp ago(Instant now, int days) {
        return Timestamp.from(now.minus(Duration.ofDays(days)));
    }
}
