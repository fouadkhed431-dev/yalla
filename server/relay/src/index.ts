export interface Env { ROOMS: DurableObjectNamespace }
const json=(value:unknown,status=200)=>new Response(JSON.stringify(value),{status,headers:{"content-type":"application/json; charset=utf-8","access-control-allow-origin":"*","cache-control":"no-store"}});
const code=()=>Array.from({length:6},()=> "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"[crypto.getRandomValues(new Uint8Array(1))[0]%32]).join("");
const token=()=>Array.from(crypto.getRandomValues(new Uint8Array(32)),b=>b.toString(16).padStart(2,"0")).join("");
export default {
 async fetch(request:Request,env:Env):Promise<Response>{
  const url=new URL(request.url);
  if(request.method==="OPTIONS") return new Response(null,{headers:{"access-control-allow-origin":"*","access-control-allow-methods":"GET,POST,OPTIONS","access-control-allow-headers":"content-type","access-control-max-age":"86400"}});
  if(url.pathname==="/health") return json({ok:true,service:"yalla-room-relay",version:1});
  if(request.method==="POST"&&url.pathname==="/v1/rooms"){
   let body:any; try{body=await request.json()}catch{return json({error:"invalid_json"},400)}
   const game=String(body.game||"").trim(); const maxPlayers=Number(body.maxPlayers);
   if(!/^[A-Za-z0-9 _-]{2,24}$/.test(game)||!Number.isInteger(maxPlayers)||maxPlayers<2||maxPlayers>10) return json({error:"invalid_room_options"},400);
   const roomCode=code(),hostToken=token();
   const id=env.ROOMS.idFromName(roomCode),stub=env.ROOMS.get(id);
   const init=await stub.fetch("https://room.internal/init",{method:"POST",headers:{"content-type":"application/json"},body:JSON.stringify({roomCode,game,maxPlayers,hostToken})});
   if(!init.ok)return json({error:"room_create_failed"},500);
   return json({roomCode,game,maxPlayers,role:"host",token:hostToken,joinUrl:url.origin+"/join/"+roomCode},201);
  }
  const match=url.pathname.match(/^\/v1\/rooms\/([A-Z0-9]{6})\/(join|ws|status)$/);
  if(match){const id=env.ROOMS.idFromName(match[1]);return env.ROOMS.get(id).fetch(new Request(new URL("/"+match[2]+url.search,"https://room.internal"),request));}
  return json({error:"not_found"},404);
 }
};
export class YallaRoom implements DurableObject {
 private state:DurableObjectState;
 constructor(state:DurableObjectState,_env:Env){this.state=state}
 private async prunePlayers():Promise<{players:any,tokens:any}>{
  const players:any=(await this.state.storage.get("players"))||{};
  const tokens:any=(await this.state.storage.get("tokens"))||{};
  const live=new Set<string>();
  for(const peer of this.state.getWebSockets()){
   try{const a=peer.deserializeAttachment() as {playerId?:string}|null;if(a?.playerId)live.add(a.playerId)}catch{}
  }
  const cutoff=Date.now()-2*60*60*1000;
  let changed=false;
  for(const [id,p] of Object.entries(players) as [string,any][]){
   if(id!=="host"&&!live.has(id)&&Number(p.lastSeen||0)<cutoff){
    delete players[id];
    for(const [key,value] of Object.entries(tokens) as [string,any][])if(value.playerId===id)delete tokens[key];
    changed=true;
   }
  }
  if(changed){await this.state.storage.put("players",players);await this.state.storage.put("tokens",tokens)}
  return {players,tokens};
 }
 async fetch(request:Request):Promise<Response>{
  const url=new URL(request.url);
  if(url.pathname==="/init"&&request.method==="POST"){
   const b:any=await request.json();
   if(await this.state.storage.get("room"))return new Response("exists",{status:409});
   await this.state.storage.put("room",{roomCode:b.roomCode,game:b.game,maxPlayers:b.maxPlayers,createdAt:Date.now(),hostId:"host"});
   await this.state.storage.put("tokens",{[b.hostToken]:{playerId:"host",role:"host"}});
   await this.state.storage.put("players",{host:{id:"host",role:"host",connected:false}});
   return new Response("ok");
  }
  const room:any=await this.state.storage.get("room"); if(!room)return new Response("room_not_found",{status:404});
  if(Date.now()-Number(room.createdAt||0)>24*60*60*1000){await this.state.storage.deleteAll();return new Response("room_expired",{status:404});}
  if(url.pathname==="/join"&&request.method==="POST"){
   let b:any;try{b=await request.json()}catch{return new Response("invalid_json",{status:400})}
   const game=String(b.game||"");if(game!==room.game)return new Response("wrong_game",{status:409});
   const {players,tokens}=await this.prunePlayers();
   const playerId=String(b.playerId||"").slice(0,64);if(!/^[A-Za-z0-9_-]{8,64}$/.test(playerId))return new Response("invalid_player",{status:400});
   const existing=Object.values(players).find((p:any)=>p.id===playerId) as any;
   const active=Object.values(players).filter((p:any)=>p.connected).length;
   if(!existing&&Object.keys(players).length>=room.maxPlayers)return new Response("room_full",{status:409});
   for(const [key,value] of Object.entries(tokens) as [string,any][])if(value.playerId===playerId)delete tokens[key];
   const playerToken=token();
   tokens[playerToken]={playerId,role:"player"};await this.state.storage.put("tokens",tokens);
   players[playerId]={id:playerId,role:"player",connected:false,lastSeen:Date.now()};await this.state.storage.put("players",players);
   return Response.json({roomCode:room.roomCode,game:room.game,token:playerToken,playerId,reconnected:!!existing,activePlayers:active,maxPlayers:room.maxPlayers});
  }
  if(url.pathname==="/status"){
   const {players}=await this.prunePlayers();
   return Response.json({roomCode:room.roomCode,game:room.game,maxPlayers:room.maxPlayers,players:Object.values(players).map((p:any)=>({id:p.id,role:p.role,connected:p.connected}))});
  }
  if(url.pathname==="/ws"){
   if(request.headers.get("Upgrade")!=="websocket")return new Response("websocket_required",{status:426});
   const accessToken=url.searchParams.get("token")||"";const tokens:any=(await this.state.storage.get("tokens"))||{};const auth=tokens[accessToken];
   if(!auth)return new Response("unauthorized",{status:401});
   const pair=new WebSocketPair();const client=pair[0],server=pair[1];server.accept();
   server.serializeAttachment({playerId:auth.playerId,role:auth.role});
   // A reconnect replaces the previous socket for this identity.
   for(const peer of this.state.getWebSockets()){
    if(peer===server)continue;
    try{const a=peer.deserializeAttachment() as {playerId?:string}|null;if(a?.playerId===auth.playerId)peer.close(4001,"replaced by reconnect")}catch{}
   }
   const players:any=(await this.state.storage.get("players"))||{};players[auth.playerId]={id:auth.playerId,role:auth.role,connected:true,lastSeen:Date.now()};await this.state.storage.put("players",players);
   const peers=this.state.getWebSockets();
   for(const peer of peers){try{peer.send(JSON.stringify({type:"presence",payload:JSON.stringify({playerId:auth.playerId,connected:true})}))}catch{}}
   // The relay announces the new player to existing clients; game screens can then assign a seat.
   if(auth.role==="player"){
    const joinWire=JSON.stringify({senderId:auth.playerId,type:"join",payload:JSON.stringify({playerId:auth.playerId})});
    for(const peer of peers){if(peer!==server){try{peer.send(joinWire)}catch{}}}
   }
   const snapshot=await this.state.storage.get("snapshot");if(snapshot)server.send(JSON.stringify({senderId:"host",type:"snapshot",payload:snapshot}));
   server.addEventListener("message",async event=>{
    try{
     const packet=JSON.parse(String(event.data));if(!packet||typeof packet.type!=="string"||typeof packet.payload!=="string"||packet.type.length>40||packet.payload.length>65536)return;
     if(packet.type==="snapshot"){if(auth.role!=="host")return;await this.state.storage.put("snapshot",packet.payload)}
     const targetId=typeof packet.targetId==="string"?packet.targetId:null;
     if(targetId&&auth.role!=="host")return;
     const wire=JSON.stringify({senderId:auth.playerId,type:packet.type,payload:packet.payload});
     for(const peer of this.state.getWebSockets()){
      if(peer===server)continue;
      try{
       if(targetId){const attachment=peer.deserializeAttachment() as {playerId?:string}|null;if(attachment?.playerId===targetId)peer.send(wire)}
       else peer.send(wire);
      }catch{}
     }
    }catch{}
   });
   const disconnect=async()=>{const stillConnected=this.state.getWebSockets().some(peer=>{try{const a=peer.deserializeAttachment() as {playerId?:string}|null;return a?.playerId===auth.playerId}catch{return false}});
    if(stillConnected)return;
    const latest:any=(await this.state.storage.get("players"))||{};if(latest[auth.playerId]){latest[auth.playerId].connected=false;latest[auth.playerId].lastSeen=Date.now();await this.state.storage.put("players",latest)}
    const wire=JSON.stringify({type:"presence",payload:JSON.stringify({playerId:auth.playerId,connected:false})});
    for(const peer of this.state.getWebSockets()){if(peer!==server){try{peer.send(wire)}catch{}}}
   };
   server.addEventListener("close",()=>{void disconnect()});server.addEventListener("error",()=>{void disconnect()});
   return new Response(null,{status:101,webSocket:client});
  }
  return new Response("not_found",{status:404});
 }
}
