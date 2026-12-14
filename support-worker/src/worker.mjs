// EnderLink support MVP. No logs, accounts, or automatic telemetry.
const REVISION="alpha7-support-r4";
const json=(body,status=200)=>new Response(JSON.stringify(body),{status,headers:{"content-type":"application/json; charset=utf-8","cache-control":"no-store","x-content-type-options":"nosniff","x-enderlink-revision":REVISION}});
class Fail extends Error {constructor(status,message){super(message);this.status=status;}}
const fail=(s,m)=>{throw new Fail(s,m)};
const enc=new TextEncoder();
const hex=b=>Array.from(new Uint8Array(b),v=>v.toString(16).padStart(2,"0")).join("");
const digest=async s=>hex(await crypto.subtle.digest("SHA-256",enc.encode(s)));
const validId=s=>typeof s==="string"&&/^[a-f0-9]{32}$/.test(s);
const validToken=s=>typeof s==="string"&&/^[a-f0-9]{64}$/.test(s);
const textField=(s,min,max)=>{if(typeof s!=="string"||s.trim().length<min||s.length>max)fail(400,"Texto inválido.");return s.trim();};
// Quote every line: user input cannot introduce the staff response marker.
const quote=s=>s.split(/\r?\n/).map(l=>"> "+l.replaceAll("@","＠")).join("\n");
async function body(req){
  if(!/^application\/json(?:;|$)/i.test(req.headers.get("content-type")||""))fail(415,"Use JSON.");
  const reader=req.body?.getReader();if(!reader)fail(400,"Corpo ausente.");
  const chunks=[];let n=0;
  try{while(true){const {value,done}=await reader.read();if(done)break;n+=value.byteLength;if(n>12000){await reader.cancel();fail(413,"Mensagem muito grande.");}chunks.push(value);}}finally{reader.releaseLock();}
  const all=new Uint8Array(n);let p=0;for(const c of chunks){all.set(c,p);p+=c.length;}
  try{const j=JSON.parse(new TextDecoder().decode(all));if(!j||typeof j!=="object"||Array.isArray(j))throw Error();return j;}catch{fail(400,"JSON inválido.");}
}
async function gh(env,path,method="GET",data){
  const token=String(env.GITHUB_TOKEN||"").trim();
  // Reject malformed credentials locally without revealing their contents.
  if(!/^[A-Za-z0-9_]+$/.test(token))fail(503,"Formato do secret GITHUB_TOKEN inválido.");
  const headers={"accept":"application/vnd.github+json","authorization":"Bearer "+token,"user-agent":"EnderLink-Support","x-github-api-version":"2022-11-28"};
  const options={method,redirect:"manual",headers};
  if(data!==undefined){headers["content-type"]="application/json";options.body=JSON.stringify(data);}
  let response;
  try{response=await fetch("https://api.github.com/repos/"+env.SUPPORT_REPO+path,options);}
  catch(e){
    // Only a fixed allowlist of categories; no raw exception, request, token or URL.
    const msg=String(e?.message||"").toLowerCase();
    const category=/header|byte|string|character/.test(msg)?"headers":/redirect/.test(msg)?"redirect":/timeout|timed out/.test(msg)?"timeout":/dns|resolve/.test(msg)?"dns":/tls|ssl|certificate/.test(msg)?"tls":"network";
    console.warn("EnderLink GitHub fetch failure",category);
    fail(503,"Falha na consulta GitHub ("+category+").");
  }
  if(!response.ok){console.warn("EnderLink upstream HTTP",response.status);fail(502,"GitHub respondeu HTTP "+response.status+".");}
  try{return await response.json();}
  catch{console.warn("EnderLink GitHub invalid JSON");fail(503,"Resposta GitHub não é JSON válido.");}
}
async function privateRepo(env){
  if(!env.DB||!env.GITHUB_TOKEN||!env.RATE_SECRET||!env.STAFF_LOGIN||!/^olanvictor\/EnderLink-Support$/i.test(env.SUPPORT_REPO||""))fail(503,"Suporte ainda não configurado.");
  const repo=await gh(env,"");
  if(!repo||typeof repo!=="object")fail(503,"Metadados do GitHub inválidos.");
  if(repo.private!==true||repo.visibility!=="private"||repo.has_issues!==true)fail(503,"Suporte indisponível por segurança.");
}
async function rate(env,key,limit,period){
  const slot=Math.floor(Date.now()/period);
  const r=await env.DB.prepare("INSERT INTO rate_limits (k,slot,n) VALUES (?,?,1) ON CONFLICT(k,slot) DO UPDATE SET n=n+1 WHERE n<?").bind(key,slot,limit).run();
  if(r.meta.changes!==1)fail(429,"Limite temporário de solicitações.");
}
async function ipKey(req,env){
  const key=await crypto.subtle.importKey("raw",enc.encode(env.RATE_SECRET),{name:"HMAC",hash:"SHA-256"},false,["sign"]);
  return hex(await crypto.subtle.sign("HMAC",key,enc.encode(Math.floor(Date.now()/86400000)+":"+(req.headers.get("CF-Connecting-IP")||"unknown"))));
}
async function authorized(req,env,id){
  if(!validId(id))fail(404,"Ticket não encontrado.");
  const token=(req.headers.get("authorization")||"").replace(/^Bearer /,"");
  if(!validToken(token))fail(404,"Ticket não encontrado.");
  const row=await env.DB.prepare("SELECT issue,token_hash FROM tickets WHERE id=? AND token_hash=?").bind(id,await digest(token)).first();
  if(!row)fail(404,"Ticket não encontrado.");
  if(!row.issue)fail(409,"Ticket ainda não confirmado. Contate o suporte se persistir.");
  return row.issue;
}
export default {async fetch(req,env){
  let stage="route";
  try{
    const u=new URL(req.url);if(u.protocol!=="https:"&&u.hostname!=="localhost"&&u.hostname!=="127.0.0.1")fail(400,"HTTPS obrigatório.");
    if(u.pathname==="/health"&&req.method==="GET")return json({service:"enderlink-support",api:1,revision:REVISION});
    const match=/^\/v1\/tickets\/([a-f0-9]{32})(?:\/(messages|close))?$/.exec(u.pathname);
    if(!(u.pathname==="/v1/tickets"&&req.method==="POST")&&!match)fail(404,"Rota não encontrada.");
    if(!env.DB||!env.RATE_SECRET)fail(503,"Suporte ainda não configurado.");
    stage="rate";
    await rate(env,"ip:"+await ipKey(req,env),90,3600000);
    if(u.pathname==="/v1/tickets"){
      stage="read-body";
      const j=await body(req);
      stage="validate-body";
      if(!validId(j.id)||!validToken(j.token))fail(400,"Credencial inválida.");
      const title=textField(j.title,3,100),message=textField(j.message,5,3000),version=textField(j.version,1,60);
      stage="digest";
      const hash=await digest(j.token);
      stage="ticket-lookup";
      const existing=await env.DB.prepare("SELECT issue FROM tickets WHERE id=? AND token_hash=?").bind(j.id,hash).first();
      if(existing){if(!existing.issue)fail(409,"Envio anterior ainda não confirmado.");return json({id:j.id,status:"created"});}
      stage="repo-check";
      await privateRepo(env);
      stage="create-rate";
      await rate(env,"create:"+await ipKey(req,env),3,86400000);
      await rate(env,"create-global",40,86400000);
      stage="ticket-reserve";
      const r=await env.DB.prepare("INSERT OR IGNORE INTO tickets(id,token_hash,issue,created_at) VALUES(?,?,NULL,?)").bind(j.id,hash,Date.now()).run();
      if(r.meta.changes!==1)fail(409,"Envio anterior ainda não confirmado.");
      // Keep the reservation on ambiguous failure: do not accidentally create duplicate issues.
      stage="issue-create";
      const issue=await gh(env,"/issues","POST",{title:"[EnderLink] "+title.replaceAll("@","＠").replace(/[\r\n]/g," "),body:"Ticket: "+j.id+"\nVersão: "+version.replaceAll("@","＠").replace(/[\r\n]/g," ")+"\n\nMensagem do aplicativo:\n"+quote(message)+"\n\nPara responder ao usuário, comece o comentário com Resposta: ."});
      stage="ticket-confirm";
      await env.DB.prepare("UPDATE tickets SET issue=? WHERE id=? AND token_hash=?").bind(issue.number,j.id,hash).run();
      return json({id:j.id,status:"created"},201);
    }
    stage="ticket-auth";
    const id=match[1],action=match[2],issue=await authorized(req,env,id);
    stage="repo-check";
    await privateRepo(env);
    stage="ticket-operation";
    if(!action&&req.method==="GET"){
      const item=await gh(env,"/issues/"+issue);
      // Only explicitly marked staff comments are exposed; never return internal issue metadata.
      let replies=[];
      for(let page=1;page<=5;page++){
        const comments=await gh(env,"/issues/"+issue+"/comments?per_page=100&page="+page);
        replies.push(...comments.filter(c=>c.user?.login?.toLowerCase()===env.STAFF_LOGIN.toLowerCase()&&typeof c.body==="string"&&c.body.startsWith("Resposta:")).map(c=>({id:String(c.id),text:c.body.slice(9).trim().slice(0,3000),date:c.created_at})));
        if(comments.length<100)break;
      }
      return json({id,state:item.state,replies:replies.slice(-100)});
    }
    if(req.method==="POST"&&action==="messages"){
      const j=await body(req),message=textField(j.message,1,3000);
      await rate(env,"message:"+id,10,86400000);
      const item=await gh(env,"/issues/"+issue);
      if(item.state!=="open")fail(409,"Ticket fechado.");
      await gh(env,"/issues/"+issue+"/comments","POST",{body:"Mensagem do aplicativo:\n"+quote(message)});
      return json({status:"sent"});
    }
    if(req.method==="POST"&&action==="close"){
      await rate(env,"close:"+id,3,86400000);
      await gh(env,"/issues/"+issue,"PATCH",{state:"closed"});
      return json({status:"closed"});
    }
    fail(405,"Método não permitido.");
  }catch(e){
    // Diagnostic stage only; never emit exception messages, headers, IDs or credentials.
    if(e instanceof Fail){if(e.status>=500)console.warn("EnderLink failure",stage,e.status);return json(e.status>=500?{error:e.message,stage}:{error:e.message},e.status);}
    console.warn("EnderLink unexpected failure",stage);
    return json({error:"Suporte temporariamente indisponível.",stage},503);
  }
},async scheduled(event,env,ctx){
  // Old pseudonymous rate counters are not needed after their window.
  ctx.waitUntil(env.DB.prepare("DELETE FROM rate_limits WHERE (k LIKE 'ip:%' AND slot<?) OR (k NOT LIKE 'ip:%' AND slot<?)").bind(Math.floor(Date.now()/3600000)-48,Math.floor(Date.now()/86400000)-2).run());
}};
