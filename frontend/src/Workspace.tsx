import {useState,useEffect} from 'react';
const paths:Record<string,string>={
 dashboard:'M3 3h7v8H3zM14 3h7v5h-7zM3 15h7v6H3zM14 12h7v9h-7z',
 history:'M5 2h10l4 4v16H5zM14 2v5h5M8 11h8M8 15h8M8 19h4',
 clients:'M14 8a4 4 0 1 1-8 0 4 4 0 1 1 8 0M2 21v-2a5 5 0 0 1 5-5h6a5 5 0 0 1 5 5v2M17 4a4 4 0 0 1 0 8M19 15q3 1 3 5',
 catalog:'M3 6l9-4 9 4-9 5zM3 6v12l9 4 9-4V6M12 11v11M7.5 4 16 8.5',
 commissions:'M3 6h18v14H3zM3 6V4l14-2v4M21 11h-7v5h7M17 13.5h.1',
 settings:'M4 6h8m4 0h4M4 12h3m4 0h9M4 18h10m4 0h2M16 6a2 2 0 1 1-4 0 2 2 0 0 1 4 0M11 12a2 2 0 1 1-4 0 2 2 0 0 1 4 0M18 18a2 2 0 1 1-4 0 2 2 0 0 1 4 0',
 plus:'M12 4v16M4 12h16', search:'M17 10a7 7 0 1 1-14 0 7 7 0 0 1 14 0M15 15l6 6',
 scan:'M3 8V3h5m8 0h5v5M3 16v5h5m8 0h5v-5M3 12h18M8 8h8M8 16h6',
 exit:'M10 3H4v18h6M9 12h12M16 7l5 5-5 5',
 save:'M4 3h13l4 4v14H4zM8 3v6h8V3M8 21v-7h9v7',
 clock:'M21 12a9 9 0 1 1-18 0 9 9 0 0 1 18 0M12 7v5l3 2',
};
export function Icon({name}:{name:string}){return <svg aria-hidden="true" width="19" height="19" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="1.75" strokeLinecap="round" strokeLinejoin="round"><path d={paths[name]}/></svg>}
export type Engine={enabled:boolean,provider:string,model:string,message:string};
export function EnginePanel({request}:{request:<T>(path:string,options?:RequestInit)=>Promise<T>}){
 const [state,setState]=useState<Engine|null>(null),[attempt,setAttempt]=useState(0);
 useEffect(()=>{let active=true;setState(null);request<Engine>('/ai/status').then(x=>{if(active)setState(x)}).catch(()=>{if(active)setState({enabled:false,provider:'',model:'',message:'No se pudo consultar el servidor.'})});return()=>{active=false}},[request,attempt]);
 const [notice,setNotice]=useState('');
 async function forget(){
   if(!confirm("¿Borrar los ejemplos aprendidos para toda la empresa? Las cotizaciones y el catálogo se conservan."))return;
   try{await request('/ai/memory',{method:'DELETE'});setNotice('Memoria borrada.')}catch{setNotice('No se pudo borrar la memoria.')}
 }
 return <section className="panel engine-panel"><div className="section-head"><h2>OpenAI · Lectura y traducción</h2><button className="secondary small" onClick={()=>setAttempt(n=>n+1)}>Consultar configuración</button></div>
 <p>{state?.enabled?'Clave configurada · '+state.model:state?.message||'Consultando…'}</p>
 <p>La memoria conserva hasta 80 ejemplos de redacción verificados para toda la empresa. Puedes desactivarla en cada lectura.</p><button className="secondary small" onClick={forget}>Borrar memoria de redacción</button> {notice}</section>
}
