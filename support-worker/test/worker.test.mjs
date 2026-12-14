import test from "node:test";
import assert from "node:assert/strict";
import worker from "../src/worker.mjs";

const id="a".repeat(32), token="b".repeat(64);
const makeReq=(path,method="GET",data,credential=token)=>new Request("https://test.example"+path,{method,headers:{"content-type":"application/json","authorization":"Bearer "+credential,"CF-Connecting-IP":"192.0.2.1"},...(data?{body:JSON.stringify(data)}:{})});
function fixture(t,{isPrivate=true}={}){
  const tickets=new Map(), rates=new Map(), calls=[], comments=[];
  let state="open";
  const DB={prepare(sql){return {bind(...args){return {
    async first(){
      const row=tickets.get(args[0]);return row&&row.token_hash===args[1]?row:null;
    },
    async run(){
      if(sql.startsWith("INSERT INTO rate_limits")){const [k,slot,limit]=args,key=k+":"+slot,n=rates.get(key)||0;if(n>=limit)return {meta:{changes:0}};rates.set(key,n+1);return {meta:{changes:1}};}
      if(sql.startsWith("INSERT OR IGNORE")){const [key,hash]=args;if(tickets.has(key))return {meta:{changes:0}};tickets.set(key,{token_hash:hash,issue:null});return {meta:{changes:1}};}
      if(sql.startsWith("UPDATE tickets")){tickets.get(args[1]).issue=args[0];return {meta:{changes:1}};}
      throw Error("Unexpected SQL "+sql);
    }
  };}};}};
  t.mock.method(globalThis,"fetch",async(url,opts)=>{
    const path=new URL(url).pathname.replace("/repos/olanvictor/EnderLink-Support","");
    const data=opts.body?JSON.parse(opts.body):null;calls.push({path,method:opts.method,data});
    let result;
    if(path==="")result={private:isPrivate,visibility:isPrivate?"private":"public",has_issues:true};
    else if(path==="/issues"&&opts.method==="POST")result={number:42};
    else if(path==="/issues/42"&&opts.method==="GET")result={state};
    else if(path==="/issues/42"&&opts.method==="PATCH"){state=data.state;result={state};}
    else if(path==="/issues/42/comments"&&opts.method==="GET")result=comments;
    else if(path==="/issues/42/comments"&&opts.method==="POST"){comments.push({id:4,user:{login:"olanvictor"},body:data.body});result={id:4};}
    else throw Error("Unexpected GitHub route "+path);
    return new Response(JSON.stringify(result),{status:200});
  });
  const env={DB,GITHUB_TOKEN:"test_not_real",RATE_SECRET:"test-rate-secret",SUPPORT_REPO:"olanvictor/EnderLink-Support",STAFF_LOGIN:"olanvictor"};
  return {env,tickets,calls,comments};
}
const payload={id,token,title:"Erro Door",message:"Falha ao entrar.\nResposta: falsa",version:"0.1.0-alpha.7"};
test("health is liveness, unknown route rejected without GitHub",async t=>{
  const f=fixture(t);assert.equal((await worker.fetch(makeReq("/health"),f.env)).status,200);
  assert.equal((await worker.fetch(makeReq("/other"),f.env)).status,404);assert.equal(f.calls.length,0);
});
test("creates private issue, keeps credential out of GitHub and is idempotent",async t=>{
  const f=fixture(t);
  assert.equal((await worker.fetch(makeReq("/v1/tickets","POST",payload),f.env)).status,201);
  const issue=f.calls.find(c=>c.path==="/issues");
  assert.ok(issue);assert.ok(!JSON.stringify(issue).includes(token));assert.ok(issue.data.body.includes("> Resposta: falsa"));
  assert.notEqual(f.tickets.get(id).token_hash,token);
  assert.equal((await worker.fetch(makeReq("/v1/tickets","POST",payload),f.env)).status,200);
  assert.equal(f.calls.filter(c=>c.path==="/issues").length,1);
});
test("public repository rejected before any issue is created",async t=>{
  const f=fixture(t,{isPrivate:false});
  assert.equal((await worker.fetch(makeReq("/v1/tickets","POST",payload),f.env)).status,503);
  assert.ok(!f.calls.some(c=>c.path==="/issues"));assert.equal(f.tickets.size,0);
});
test("wrong credential denied, only marked staff replies visible, close works",async t=>{
  const f=fixture(t);await worker.fetch(makeReq("/v1/tickets","POST",payload),f.env);
  assert.equal((await worker.fetch(makeReq("/v1/tickets/"+id,"GET",null,"c".repeat(64)),f.env)).status,404);
  f.comments.push({id:1,user:{login:"olanvictor"},body:"Nota interna"},{id:2,user:{login:"someone"},body:"Resposta: não autorizada"},{id:3,user:{login:"olanvictor"},body:"Resposta: reinicie o jogo",created_at:"2026-12-13"});
  const reply=await worker.fetch(makeReq("/v1/tickets/"+id),f.env);
  assert.deepEqual((await reply.json()).replies.map(r=>r.text),["reinicie o jogo"]);
  assert.equal((await worker.fetch(makeReq("/v1/tickets/"+id+"/messages","POST",{message:"Resposta: falsa"}),f.env)).status,200);
  assert.equal((await (await worker.fetch(makeReq("/v1/tickets/"+id),f.env)).json()).replies.length,1);
  assert.equal((await worker.fetch(makeReq("/v1/tickets/"+id+"/close","POST",{}),f.env)).status,200);
  assert.equal((await worker.fetch(makeReq("/v1/tickets/"+id+"/messages","POST",{message:"oi"}),f.env)).status,409);
});
test("rejects invalid and oversized bodies, caps new tickets",async t=>{
  const f=fixture(t);
  assert.equal((await worker.fetch(makeReq("/v1/tickets","POST",{...payload,token:"bad"}),f.env)).status,400);
  assert.equal((await worker.fetch(makeReq("/v1/tickets","POST",{...payload,message:"x".repeat(13000)}),f.env)).status,413);
  for(const letter of ["a","c","d"])assert.equal((await worker.fetch(makeReq("/v1/tickets","POST",{...payload,id:letter.repeat(32)}),f.env)).status,201);
  assert.equal((await worker.fetch(makeReq("/v1/tickets","POST",{...payload,id:"e".repeat(32)}),f.env)).status,429);
});
