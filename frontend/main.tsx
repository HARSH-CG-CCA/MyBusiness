import React, { useEffect, useState } from "react";
import { createRoot } from "react-dom/client";
import { Activity, ArrowRight, Building2, ChevronRight, CircleCheck, Clock3, Fingerprint,
  Home, Inbox, LogIn, LogOut, Mail, Plus, RefreshCw, Search, ShieldCheck, UserPlus, Users, X,
  Smartphone, ReceiptText, ShoppingBag, Download } from "lucide-react";
import "./style.css";

type Org = {id:string; name:string};
type Person = {id:number; org:string; name:string; email:string};
type Profile = Person & {roles:string; sites:string; products:string; apps:string};
type Invitation = Profile & {status:string; expires:number; company:string};
type Workspace = {
  actor:string; staff:boolean; groups:Org[]; directory:Org[]; roles:Record<string,string>;
  applications:(Person & {status:string;company:string})[]; inbox:Invitation[];
};
const fields = ["roles","sites","products","apps"] as const;
type Group = {
  permissions:Record<string,string[]>;
  people:Profile[]; invitations:Invitation[];
  authority:Record<typeof fields[number],string[]>;
  events:{id:number; actor:string; detail:string; created:string}[];
};
type Action = (path:string, method:string, body?:object) => void;
const accounts = [
  ["elin","Superuser"],["oskar","Scoped administrator"],["maya","Finance user"],
  ["staff","Internal admin"],["alex","Applicant"],["ida","Invitee"],
  ["sara","Purchaser + viewer"],["lars","Viewer"],["robin","Multi-company user"],
  ["review","Pending applicant"],["declined","Rejected applicant"],
  ["owner@company01.example.test","Aurora superuser"],
  ["invite1@company01.example.test","Pending invitation"],
  ["invite4@company01.example.test","Expired invitation"]
];

function api<T>(path:string):Promise<T>;
function api(path:string,method:string,body?:object):Promise<void>;
async function api(path:string, method="GET", body?:object):Promise<unknown> {
  const response = await fetch("/api"+path,{method,headers:{"Content-Type":"application/json"},body:JSON.stringify(body)});
  const text = await response.text();
  if (!response.ok) {
    const message = text.startsWith("{") && JSON.parse(text).message;
    throw new Error(message || `Request failed (${response.status}). Refresh and try again.`);
  }
  if (method==="GET") return JSON.parse(text);
}

function Brand() {
  return <strong className="brand"><i/>MyBusiness</strong>;
}

function Login({signIn,error,busy}:{signIn:(email:string,register:boolean)=>void;error:string;busy:boolean}) {
  const [email,setEmail] = useState("elin@example.test");
  const [english,setEnglish] = useState(true);
  const [register,setRegister] = useState(false);
  const [topic,setTopic] = useState("");
  const [search,setSearch] = useState("");
  const dialog = React.useRef<HTMLDialogElement>(null);
  const t = (sv:string,en:string)=>english?en:sv;
  const business = t("Företag","Business");
  const find = t("Sök","Search");
  const login = t("Logga in på MyBusiness","Sign in to MyBusiness");
  const create = t("Skapa MyBusiness-konto","Create MyBusiness account");
  const topics = [
    [t("Telefoni","Telephony"),t("Hantera behörigheter för mobilabonnemang.","Manage access to mobile subscriptions.")],
    [t("Uppkoppling","Connectivity"),t("Tilldela användare åtkomst till bredband.","Give users access to broadband services.")],
    [t("IT-tjänster och säkerhet","IT services and security"),t("Hantera roller och åtkomst till applikationer.","Manage roles and access to applications.")],
    [t("Kampanjer och inspiration","Offers and inspiration"),t("Inga kampanjer i denna demo.","No offers in this demo.")],
    ["Support",t("Kontakta din administratör för en ny inbjudan.","Contact your administrator for a new invitation.")]
  ];
  function open(application:boolean) {
    setRegister(application);
    setEmail(application?"alex@example.test":"elin@example.test");
    dialog.current?.showModal();
  }
  return <div className="landing" lang={english?"en":"sv"}>
    <div className="utility">
      {[t("Privat","Personal"),business,t("Fastighet","Property")].map(item=>
        <button key={item} className={item===business?"active":""} onClick={()=>setTopic(item===business?"":item)}>{item}</button>)}
      <div className="space"/>
      {["SV","EN"].map((lang,i)=><button key={lang} className={english===Boolean(i)?"active":""}
        onClick={()=>{setEnglish(Boolean(i));setTopic("")}}>{lang}</button>)}
    </div>
    <div className="sitebar">
      <button onClick={()=>setTopic("")}><img src="/brand.png" alt="Telia"/></button>
      <div className="topics">{topics.map(([label])=><button key={label} onClick={()=>setTopic(topic===label?"":label)}>{label}</button>)}</div>
      <div className="space"/>
      <button onClick={()=>{setSearch("");setTopic(topic===find?"":find)}}><Search/>{find}</button>
      <button onClick={()=>open(false)}><LogIn/>{t("Logga in","Sign in")}</button>
    </div>
    {topic && <div className="topic">
      <button aria-label="Close" onClick={()=>setTopic("")}><X/></button>
      {topic===find ? <>
        <input type="search" autoFocus placeholder={find} aria-label={find} value={search} onChange={e=>setSearch(e.target.value)}/>
        {[...topics.map(([label])=>label),login,create].filter(item=>item.toLowerCase().includes(search.toLowerCase())).map(item=>
          <button key={item} onClick={()=>item===login||item===create?open(item===create):setTopic(item)}>{item}<ArrowRight/></button>)}
      </> : <><h2>{topic}</h2><p>{topics.find(([label])=>label===topic)?.[1] || t("Den här demon visar endast företagstjänster.","This demo covers business services only.")}</p></>}
    </div>}
    <section className="hero">
      <div className="heroCopy">
        <div className="breadcrumbs"><Home/><button onClick={()=>setTopic("")}>{business}</button> /
          <button onClick={()=>setTopic(find)}>{t("Mer från Telia","More from Telia")}</button> / MyBusiness</div>
        <h1>MyBusiness</h1>
        <p>{t("En företagsportal som ger dig full överblick och smidig hantering av dina tjänster hos oss.",
          "Your business portal for a complete overview and easy management of your services.")}</p>
        <div className="heroActions"><button onClick={()=>open(false)}>{login}<ArrowRight/></button>
          <button onClick={()=>open(true)}>{create}<ArrowRight/></button></div>
      </div>
      <img className="office" src="/office.png" alt=""/>
    </section>
    <div className="publicContent">
      <section>
        <h2>{t("Ditt företag i MyBusiness","Manage your business in one place")}</h2>
        <p>{t("Vad du kan se beror på din roll och din behörighet.","Your role and assigned services determine what you can see and change.")}</p>
        <div className="features">
          {[
            {Icon:Smartphone,title:t("Abonnemang","Subscriptions"),copy:t("Se aktiva och pausade tjänster per kontor. Superanvändare kan pausa och återaktivera dem.","Find mobile and broadband plans by office. Superusers can pause and resume services.")},
            {Icon:ReceiptText,title:t("Fakturor","Invoices"),copy:t("Se öppna och betalda fakturor. Ekonomianvändare kan ladda ner kopior.","Check open and paid invoices. Finance users can download copies for their records.")},
            {Icon:ShoppingBag,title:t("Beställningar","Orders"),copy:t("Beställ en tjänst för ett kontor och följ orderstatus.","Choose a plan for an authorized site, see its monthly cost and track or cancel submitted orders.")}
          ].map(({Icon,title,copy})=><div key={title}><Icon/><h3>{title}</h3><p>{copy}</p>
            <button onClick={()=>open(false)}>{t("Logga in","Sign in")}<ArrowRight/></button></div>)}
        </div>
      </section>
      <section className="accessInfo">
        <div><ShieldCheck/><h2>{t("Vem får göra vad?","Who can do what?")}</h2>
          <p>{t("Behörigheter gäller inom vald kundgrupp, ort, produkt och applikation.","Each grant applies to a customer group, site, product and application. A colleague with access to mobile services in Stockholm cannot automatically see broadband in Gothenburg.")}</p>
        </div>
        <div>{[
          [t("Superanvändare","Superuser"),t("Hantera hela gruppen och överför ansvaret.","Manage the entire group, including services, administrators and ownership transfers.")],
          [t("Administratör","Administrator"),t("Hantera användare inom din behörighet.","Invite and manage non-admin users within your scope. Service access requires separate roles.")],
          [t("Ekonomi och inköp","Finance and purchasing"),t("Ekonomi hanterar fakturor. Inköpare gör beställningar.","Finance can download invoices. Purchasers can place and cancel orders. Assign the two roles separately or together.")],
          [t("Läsbehörighet","Viewer"),t("Se tilldelade tjänster utan att ändra dem.","Read assigned service records without changing them or downloading invoices.")]
        ].map(([role,text])=><div key={role}><h3>{role}</h3><p>{text}</p></div>)}</div>
      </section>
      <section className="questions"><h2>{t("Vanliga frågor","Frequently asked questions")}</h2>
        {[
          [t("Hur registrerar jag ett företag?","How do I register a company?"),t("Skapa ett konto, välj företag och skicka in ansökan. En administratör granskar ansökan om firmatecknaren inte kan verifieras.","Choose Create MyBusiness account, sign in with a demo identity and select your organization. A matching signatory is approved automatically. Other applications go to staff for review.")],
          [t("Jag har fått en inbjudan. Vad gör jag?","How do I accept an invitation?"),t("Logga in med samma e-postadress och öppna My inbox. Inbjudan gäller i sju dagar.","Sign in with the invited email and open My inbox. Accept within seven days. An invitation alone does not grant access.")],
          [t("Varför saknas en tjänst?","Why is a service missing?"),t("Kontrollera kundgruppen och be administratören granska dina behörigheter.","Check the selected customer group. Ask your administrator to check your role, sites, products and applications. Having a role alone may not be enough.")]
        ].map(([q,a])=><details key={q}><summary>{q}</summary><p>{a}</p></details>)}
      </section>
      <footer><b>MyBusiness</b><button onClick={()=>open(true)}>{create}<ArrowRight/></button></footer>
    </div>
    <dialog ref={dialog} lang="en">
    <form inert={busy} onSubmit={e=>{e.preventDefault();signIn(email,register)}}>
      <div className="row"><small>LOCAL DEMO</small><button type="button" aria-label="Close" onClick={()=>dialog.current?.close()}><X/></button></div>
      <h2>{register?"Register a company":"Sign in"}</h2>
      <p>{register?"Use a demo applicant identity to open Registrations.":"Choose a sample identity or enter the address of a demo invitation."}</p>
      <div className="choices">{accounts.map(([id,label])=>{
        const address = id.includes("@")?id:id+"@example.test";
        return <button type="button" key={id} aria-pressed={email===address} onClick={()=>setEmail(address)}>{label}</button>;
      })}</div>
      <label>Email address<input type="email" value={email} required onChange={e=>setEmail(e.target.value)}/></label>
      {error && <div role="alert">{error}</div>}
      <button className="primary"><Fingerprint/>Sign in with demo BankID<ArrowRight/></button>
      <p className="note">Simulated identity only. Use fictional data. Portal language: English.</p>
    </form>
    </dialog>
  </div>;
}

function PersonName({user}:{user:Person}) {
  return <div className="person"><span className="avatar">{user.name.split(/\s+/).map(s=>s[0]).join("").slice(0,2)}</span>
    <div><b>{user.name}</b><div className="note">{user.email}</div></div></div>;
}

function AccessForm({group,workspace,user,save,close,error,busy}:{group:Group;workspace:Workspace;user?:Profile;save:Action;close:()=>void;error:string;busy:boolean}) {
  const owner = group.authority.roles.includes("Superuser");
  const [superInvite,setSuperInvite] = useState(false);
  const dialog = React.useRef<HTMLDialogElement>(null);
  useEffect(()=>{dialog.current?.showModal()},[]);
  return <dialog ref={dialog} onCancel={close}>
    <form inert={busy} onSubmit={e=>{
      e.preventDefault();
      const data = new FormData(e.currentTarget);
      const access = Object.fromEntries(fields.map(field=>[field,superInvite ?
        (field==="roles"?["Superuser"]:group.authority[field]) : data.getAll(field)]));
      save(user?`/profiles/${user.id}`:"/invitations",user?"PUT":"POST",
        {...access,name:user?.name||String(data.get("name")).trim(),email:user?.email||String(data.get("email")).trim().toLowerCase()});
    }}>
      <div className="row"><h2>{user?"Edit permissions":"Invite user"}</h2><button type="button" aria-label="Close" onClick={close}><X/></button></div>
      {user ? <PersonName user={user}/> : <>
        <label>Full name<input name="name" required maxLength={100}/></label>
        <label>Work email<input name="email" type="email" required/></label>
        {workspace.staff && !group.people.some(p=>p.roles==="Superuser") &&
          <label className="check"><input type="checkbox" checked={superInvite} onChange={e=>setSuperInvite(e.target.checked)}/>Invite as superuser with full group access</label>}
      </>}
      {!superInvite && fields.map((field,index)=><fieldset key={field}>
        <legend>{["Roles","Organization scope","Products & services","Applications"][index]}</legend>
        { (field==="roles"?Object.keys(workspace.roles).sort().filter(r=>r!=="Superuser" && (owner||r!=="Administrator")):group.authority[field])
          .map(item=><label key={item} className="check"><input type="checkbox" name={field} value={item} defaultChecked={user?.[field].split(",").includes(item)}/>
            <span>{item}{field==="roles" && <span className="note">{workspace.roles[item]}</span>}</span></label>)}
      </fieldset>)}
      {!superInvite && <p className="note">Select at least one option per section.</p>}
      {error && <div role="alert">{error}</div>}
      <div className="row"><button type="button" onClick={close}>Cancel</button>
        <button className="primary">{user?"Save changes":"Send invitation"}</button></div>
      {user && <div className="row danger">
        <button type="button" onClick={()=>confirm(`Remove ${user.name} from this group?`) && save(`/profiles/${user.id}`,"DELETE")}>Remove access</button>
        {owner && !workspace.staff && <button type="button" onClick={()=>confirm(`Give full control to ${user.name} and become an administrator?`) && save(`/profiles/${user.id}/transfer`,"POST")}>Transfer superuser</button>}
      </div>}
    </form>
  </dialog>;
}

const services = [
  {app:"Subscriptions",label:"Subscriptions",Icon:Smartphone},
  {app:"Billing",label:"Invoices",Icon:ReceiptText},
  {app:"Orders",label:"Orders",Icon:ShoppingBag}
];
type ServiceRecord = {id:number;site:string;product:string;description:string;status:string;amount:number;created:string};
type ServiceData = {records:ServiceRecord[];plans:{name:string;amount:number}[]};

function ServicePage({group,app,path,act}:{group:Group;app:string;path:string;act:Action}) {
  const [data,setData] = useState<ServiceData>();
  const [error,setError] = useState("");
  const [filter,setFilter] = useState("");
  const [term,setTerm] = useState("");
  const actions = group.permissions[app];
  const url = `${path}/business/${app}`;
  useEffect(()=>{
    let active = true;
    api<ServiceData>(url).then(result=>{if(active)setData(result)})
      .catch(e=>{if(active)setError(e.message)});
    return ()=>{active=false};
  },[url,group]);
  if (!actions) return <p>Access changed. Select another service.</p>;
  if (!data) return <p>{error||"Loading service records..."}</p>;
  const rows = data.records.filter(r=>(!filter||r.status===filter) &&
    `#${r.id} ${r.description} ${r.product} ${r.site}`.toLowerCase().includes(term.toLowerCase().trim()));
  const total = rows.reduce((sum,row)=>sum+row.amount,0);
  return <>
    <div className="scope">
      <b>{actions.length===1?"Read only":actions.includes("download")?"View and download":actions.includes("manage")?"Manage subscriptions":"Manage orders"}</b>
      <span>{group.authority.sites.join(", ")} &middot; {group.authority.products.join(", ")}</span>
    </div>
    {actions.includes("purchase") && <form className="orderForm" onSubmit={e=>{
      e.preventDefault();
      const order = Object.fromEntries(new FormData(e.currentTarget));
      if (confirm(`Submit an order for ${order.plan} in ${order.site}?`)) act(url,"POST",order);
    }}>
      <label>Office<select name="site">{group.authority.sites.map(s=><option key={s}>{s}</option>)}</select></label>
      <label>Service plan<select name="plan">{data.plans.map(p=><option key={p.name} value={p.name}>{p.name} - {p.amount} SEK/month</option>)}</select></label>
      <button className="primary"><Plus/>Place order</button>
    </form>}
    <div className="row summary">
      <input type="search" placeholder="Search by number, site or service" aria-label="Search service records" value={term} onChange={e=>setTerm(e.target.value)}/>
      <b>{rows.length} records &middot; {total.toLocaleString("en-GB")} SEK{app!=="Billing"?" in listed monthly prices":""}</b>
      <select aria-label="Filter by status" value={filter} onChange={e=>setFilter(e.target.value)}>
        <option value="">All statuses</option>
        {[...new Set(data.records.map(r=>r.status))].map(s=><option key={s}>{s}</option>)}
      </select>
    </div>
    <section className="panel">{rows.map(r=>{
      const next = app==="Orders"?"Cancelled":r.status==="Active"?"Paused":"Active";
      const action = next==="Cancelled"?"Cancel order":next==="Paused"?"Pause":"Resume";
      return <article key={r.id}>
        <div><b>#{r.id} &middot; {r.description}</b><span className="note">{r.site} / {r.product} &middot; {new Date(r.created).toLocaleDateString("en-GB")}</span></div>
        <span>{r.amount} SEK{app!=="Billing"?"/mo":""}</span><small>{r.status}</small>
        {actions.includes("download") && <a href={`/api${url}/${r.id}/download`} download><Download size={16}/> Download</a>}
        {(actions.includes("manage") || (actions.includes("purchase") && r.status==="Submitted")) &&
          <button onClick={()=>confirm(`${action} #${r.id} at ${r.site}?`) && act(`${url}/${r.id}`,"PUT",{status:next})}>{action}</button>}
      </article>;
    })}</section>
  </>;
}

function App() {
  const [ws,setWs] = useState<Workspace>();
  const [org,setOrg] = useState("");
  const [group,setGroup] = useState<Group>();
  const [page,setPage] = useState("Users & access");
  const [query,setQuery] = useState("");
  const [modal,setModal] = useState<Profile|"invite">();
  const [error,setError] = useState("");
  const [busy,setBusy] = useState(false);
  const [notice,setNotice] = useState("");
  const [ready,setReady] = useState(false);
  const path = `/groups/${org}`;
  const owner = group?.authority.roles.includes("Superuser");
  const manager = owner || group?.authority.roles.includes("Administrator");
  const selected = ws?.groups.find(g=>g.id===org);
  const service = services.find(s=>s.label===page);

  function navigate(next:string) { setPage(next);setQuery("");setError("");setNotice(""); }
  async function refresh(target:string,initial=false) {
    const workspace = await api<Workspace>("/workspace");
    const id = workspace.groups.find(o=>o.id===target)?.id || workspace.groups[0]?.id || "";
    const data = id ? await api<Group>("/groups/"+id) : undefined;
    setGroup(data);setOrg(id);setWs(workspace);
    if (initial || !id) navigate(workspace.staff?"Customer groups":id?"Users & access":workspace.inbox.length?"My inbox":"Registrations");
  }
  async function run(task:()=>Promise<void>) {
    setBusy(true);setError("");setNotice("");
    try { await task(); }
    catch (e) { setError(e instanceof Error?e.message:"Unable to complete request."); }
    finally { setBusy(false);setReady(true); }
  }
  useEffect(()=>{void run(async()=>{
    if (await api<boolean>("/session")) await refresh("",true);
  })},[]);
  const act:Action = (url,method,body)=>void run(async()=>{
    await api(url,method,body);
    setModal(undefined);
    await refresh(org);
    setNotice(method==="POST" && url.endsWith("/invitations")?"Invitation delivered to the demo inbox.":"Changes saved.");
  });
  const matches = (item:object)=>Object.values(item).join(" ").toLowerCase().includes(query.trim().toLowerCase());
  const invitations = group?.invitations || [];
  const pending = invitations.filter(i=>i.status==="Pending").length;
  const inbox = page==="My inbox";
  const nav = [
    ...services.filter(s=>group?.permissions[s.app]),
    ...(org?[{label:"Users & access",Icon:Users},{label:"Invitations",Icon:Mail},{label:"Roles",Icon:ShieldCheck}]:[]),
    {label:"Customer groups",Icon:Building2},{label:"Registrations",Icon:Clock3},
    {label:"My inbox",Icon:Inbox},...(owner?[{label:"Activity",Icon:Activity}]:[])
  ];
  const feedback = error && <div role="alert">{error}</div>;
  return <>
    <div inert={busy}>
    {!ws ? ready && <Login error={error} busy={busy} signIn={(email,register)=>void run(async()=>{
      await api("/session","POST",{email,verified:true});await refresh("",true);
      if (register) navigate("Registrations");
    })}/> : <>
      <header><Brand/><small>{ws.staff?"INTERNAL ADMIN":"CUSTOMER PORTAL"}</small>
        <span className="account">{ws.actor}</span>
        <button title="Sign out" aria-label="Sign out" onClick={()=>void run(async()=>{
          await api("/session","DELETE");setWs(undefined);setGroup(undefined);setOrg("");
        })}><LogOut/></button></header>
      <div className="layout"><aside>
        {org && <label>Customer group<select value={org} onChange={e=>{
          const id=e.target.value;void run(async()=>{await refresh(id);navigate("Users & access")});
        }}>{ws.groups.map(g=><option value={g.id} key={g.id}>{g.name}</option>)}</select></label>}
        <nav>{nav.map(({label,Icon})=><button key={label} aria-current={page===label?"page":undefined} onClick={()=>navigate(label)}>
          <Icon/>{label}{label==="Invitations" && pending>0 && <b>{pending}</b>}</button>)}</nav>
        <p className="note">Local demo &middot; Simulated BankID</p>
      </aside>
      <main><div className="crumb">Administration <ChevronRight/> {selected?.name || "MyBusiness"}
        <button title="Refresh" aria-label="Refresh" onClick={()=>void run(()=>refresh(org))}><RefreshCw/></button></div>
        <div className="row title"><h1>{page}</h1>
          {manager && ["Users & access","Invitations"].includes(page) && <button className="primary" onClick={()=>setModal("invite")}><UserPlus/>Invite user</button>}
        </div>
        {notice && <p className="success" role="status"><CircleCheck/>{notice}</p>}
        {group && page==="Users & access" && <div className="stats">
          <div><Users/><span>Active users<b>{group.people.length}</b></span></div>
          <button onClick={()=>navigate("Invitations")}><Mail/><span>Pending invitations<b>{pending}</b></span></button>
          <button onClick={()=>navigate("Roles")}><ShieldCheck/><span>Available roles<b>{Object.keys(ws.roles).length}</b></span></button>
        </div>}
        {["Users & access","Invitations","Customer groups","Registrations","Activity","My inbox"].includes(page) && <div className="search"><Search/>
          <input type="search" aria-label="Search" placeholder={page==="Customer groups"?"Search by company or number":page==="Users & access"?"Search by name, email or role":"Search records"} value={query} onChange={e=>setQuery(e.target.value)}/></div>}
        {service && group ? <ServicePage key={path+service.app} group={group} app={service.app} path={path} act={act}/> :
        <section className="panel">
        {page==="Users & access" && group?.people.filter(matches).map(person=>
          <article key={person.id}><PersonName user={person}/>
            <div className="access"><b>{person.roles.replaceAll(",",", ")}</b>
            <span className="note">{person.sites.replaceAll(",",", ")}</span></div>
            <div className="access">{person.products.replaceAll(",",", ")}<span className="note">{person.apps.replaceAll(",",", ")}</span></div>
            {manager && person.roles!=="Superuser" && person.email!==ws.actor ?
              <button aria-label={`Edit ${person.name}`} onClick={()=>setModal(person)}>Edit<ChevronRight/></button>:
              <small>{person.email===ws.actor?"You":"Owner"}</small>}
          </article>)}
        {(page==="Invitations" || inbox) && (inbox?ws.inbox:invitations).filter(matches).map(i=>
          <article key={i.id}><PersonName user={i}/><div>{i.company} &middot; {i.roles}
            <span className="note">{i.sites} / {i.products} / {i.apps}</span>
            <span className="note">Expiry: {new Date(i.expires).toLocaleDateString()}</span></div><small>{i.status}</small>
            {i.status==="Pending" && (inbox ?
              <button className="primary" onClick={()=>act(`/invitations/${i.id}/accept`,"POST")}>Accept</button>:
              <button onClick={()=>confirm("Cancel this invitation?") && act(`${path}/invitations/${i.id}`,"DELETE")}>Cancel</button>)}
          </article>)}
        {page==="Roles" && Object.entries(ws.roles).map(([role,description])=>
          <article key={role}><ShieldCheck/><b>{role}</b><span>{description}</span></article>)}
        {page==="Customer groups" && ws.groups.filter(matches).map(g=>
          <article key={g.id}><Building2/><b>{g.name}</b>{g.id}<button onClick={()=>void run(async()=>{await refresh(g.id);navigate("Users & access")})}>Open<ChevronRight/></button></article>)}
        {page==="Registrations" && ws.applications.filter(matches).map(a=>
          <article key={a.id}><PersonName user={a}/><div>{a.company}<span className="note">{a.org}</span></div><small>{a.status}</small>
            {ws.staff && a.status==="Pending" && [true,false].map(approve=>
              <button key={String(approve)} onClick={()=>act(`/registrations/${a.id}/decision`,"POST",{approve})}>{approve?"Approve":"Reject"}</button>)}
          </article>)}
        {page==="Activity" && group?.events.filter(matches).map(event=>
          <article key={event.id}><Activity/><b>{event.detail}</b>{event.actor}<span className="note">{new Date(event.created).toLocaleString()}</span></article>)}
        </section>}
        {((page==="Registrations" && !ws.staff)||(page==="Customer groups" && ws.staff)) && ws.directory.length>0 &&
          <form className="registration" onSubmit={e=>{
            e.preventDefault();act(ws.staff?"/groups":"/registrations","POST",Object.fromEntries(new FormData(e.currentTarget)));
          }}>
            <h2>{ws.staff?"Create customer group":"Register a company"}</h2>
            <label>Organization<select name="org" required>{ws.directory.map(g=><option key={g.id} value={g.id}>{g.name} &middot; {g.id}</option>)}</select></label>
            {!ws.staff && <label>Applicant name<input name="name" required maxLength={100}/></label>}
            <button className="primary"><Plus/>{ws.staff?"Create group":"Submit application"}</button>
          </form>}
      </main></div>
      {modal && group && <AccessForm group={group} workspace={ws} error={error} busy={busy} user={modal==="invite"?undefined:modal}
        close={()=>{setModal(undefined);setError("")}} save={(suffix,method,body)=>act(path+suffix,method,body)}/>}
    </>}
    </div>
    {!modal && feedback}
    {busy && <div role="status" className="loading">Loading...</div>}
  </>;
}

createRoot(document.getElementById("root")!).render(<App/>);
