import {json} from './protocol.mjs';
const paths=new Set(['signup','login','reset','resend']);
const err=(status,error)=>json(status,{error});
export async function firebaseAuth(request,body,{key,rate,issue,fetcher=(url,options)=>globalThis.fetch(url,options)}){
 const action=new URL(request.url).pathname.split('/').pop();
 if(!paths.has(action))return err(404,'Operação não encontrada.');
 if(request.method!=='POST'||request.headers.get('Origin')!==new URL(request.url).origin)return err(403,'Origem inválida');
 const email=typeof body.email==='string'?body.email.trim().toLowerCase():'';
 if(email.length>254||!/^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(email))return err(400,'E-mail inválido.');
 const password=body.password;
 if(action!=='reset'&&(typeof password!=='string'||password.length<(action==='signup'?12:1)||password.length>128))return err(400,'Informe uma senha válida (novas contas: 12 a 128 caracteres).');
 if(!key||!/^[-_A-Za-z0-9]{20,100}$/.test(key))return err(503,'Autenticação Firebase ainda não configurada.');
 const ip=request.headers.get('CF-Connecting-IP')||'local';
 if(!rate('firebase:'+action+':'+ip,action==='login'?30:10,600000)||!rate('firebase:'+action+':'+email,action==='login'?10:3,600000))return err(429,'Aguarde antes de tentar novamente.');
 let phase='request';
 const diagnostic=(code,status=503)=>{console.warn('sentinel-auth',code);return err(status,'Serviço de autenticação indisponível. Tente novamente. ['+code+']');};
 async function call(method,data){
  phase=method;
  const r=await fetcher('https://identitytoolkit.googleapis.com/v1/accounts:'+method+'?key='+encodeURIComponent(key),{method:'POST',redirect:'manual',headers:{'Content-Type':'application/json','X-Firebase-Locale':'pt-BR'},body:JSON.stringify(data)});
  // Older Workers compatibility dates do not support redirect:"error".
  // Never follow redirects with credentials or API keys.
  if(r.status>=300&&r.status<400)throw new Error('Unexpected upstream redirect');
  const result=await r.json();
  return {ok:r.ok,status:r.status,data:result};
 }
 function providerFailure(r){
  const message=r.data?.error?.message;
  const reasons=Array.isArray(r.data?.error?.details)?r.data.error.details.map(x=>x?.reason):[];
  if(['API_KEY_INVALID','API_KEY_SERVICE_BLOCKED','API_KEY_HTTP_REFERRER_BLOCKED','API_KEY_IP_ADDRESS_BLOCKED','SERVICE_DISABLED'].some(x=>reasons.includes(x)||message===x)||message==='CONFIGURATION_NOT_FOUND'||message==='OPERATION_NOT_ALLOWED'||message==='API key not valid. Please pass a valid API key.')return diagnostic('AUTH-CONFIG');
  if(r.status===429||message==='TOO_MANY_ATTEMPTS_TRY_LATER')return err(429,'Muitas tentativas. Aguarde antes de tentar novamente.');
  if(r.status>=500||r.status===403)return diagnostic('AUTH-PROVIDER');
  return null;
 }
 try{
  if(action==='reset'){const r=await call('sendOobCode',{requestType:'PASSWORD_RESET',email});if(!r.ok&&r.data.error?.message!=='EMAIL_NOT_FOUND')return providerFailure(r)||diagnostic('AUTH-EMAIL');return json(200,{ok:true});}
  const credentials=await call(action==='signup'?'signUp':'signInWithPassword',{email,password,returnSecureToken:true});
  if(!credentials.ok||!credentials.data.idToken){const failure=providerFailure(credentials);if(failure)return failure;if(credentials.ok)return diagnostic('AUTH-RESPONSE');if(action==='signup'&&credentials.data.error?.message==='EMAIL_EXISTS')return err(400,'Não foi possível criar a conta. Tente entrar ou recuperar a senha.');return err(action==='signup'?400:401,action==='signup'?'Não foi possível criar a conta. Confira os dados e tente novamente.':'E-mail ou senha inválidos, ou acesso temporariamente bloqueado.');}
  const {idToken,localId}=credentials.data;
  const lookup=await call('lookup',{idToken});const u=lookup.data.users?.[0];
  if(!lookup.ok)return providerFailure(lookup)||diagnostic('AUTH-LOOKUP');
  if(!u||u.disabled===true||!u.localId||u.localId!==localId||u.email?.toLowerCase()!==email)return err(401,'Não foi possível validar a conta.');
  if(action==='signup'||action==='resend'){
   if(u.emailVerified===true)return json(200,{ok:true,verified:true});
   const sent=await call('sendOobCode',{requestType:'VERIFY_EMAIL',idToken});if(!sent.ok)return providerFailure(sent)||diagnostic('AUTH-EMAIL');return json(200,{ok:true,verificationSent:true});
  }
  if(u.emailVerified!==true)return err(403,'Confirme seu e-mail antes de entrar. Se necessário, use Reenviar confirmação.');
  phase='session';
  return await issue({id:'firebase:'+u.localId,email:u.email,email_confirmed_at:'verified'},request);
 }catch{const code=({signInWithPassword:'AUTH-LOGIN',signUp:'AUTH-SIGNUP',lookup:'AUTH-LOOKUP',sendOobCode:'AUTH-EMAIL',session:'AUTH-SESSION'})[phase]||'AUTH-REQUEST';return diagnostic(code);}
}
