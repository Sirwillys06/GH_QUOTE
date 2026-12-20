import {Engine,Icon} from './Workspace';
import {useEffect,useState} from 'react';

type Item={initial?:string,description:string,quantity:number|null,baseUnitPrice:number|null,evidence:string,warning:string,quantityOrigin?:string,sourceLineTotal?:number|null,sourceUnitPrice?:number|null};
type Result={items:Item[],warnings:string[],writtenSubtotal?:number|null};
type Line={description:string,quantity:number,baseUnitPrice:number,commissionRate:string};
type Props={onPending:(value:boolean)=>void,request:<T>(path:string,options?:RequestInit)=>Promise<T>,onApply:(items:Line[])=>void,capacity:number,catalogAvailable?:boolean};
const MAX_FILE=10*1024*1024,MAX_TOTAL=20*1024*1024;
const valid=(i:Item)=>i.description.trim().length>0&&i.description.length<=10000&&i.quantity!==null&&Number.isInteger(i.quantity)&&i.quantity>=1&&i.quantity<=10000&&i.baseUnitPrice!==null&&Number.isSafeInteger(i.baseUnitPrice)&&i.baseUnitPrice>=0&&i.baseUnitPrice<=100000000000;
const numberOrNull=(s:string)=>s.trim()===''?null:Number(s);
const cop=(n:number|bigint)=>new Intl.NumberFormat('es-CO',{style:'currency',currency:'COP',maximumFractionDigits:0}).format(n);

export default function AiImport({onPending,request,onApply,capacity,catalogAvailable}:Props){
 const [enabled,setEnabled]=useState<boolean|null>(null),[files,setFiles]=useState<File[]>([]),[consent,setConsent]=useState(false),[catalogStyle,setCatalogStyle]=useState(false),[busy,setBusy]=useState(false),[error,setError]=useState(''),[result,setResult]=useState<Result|null>(null),[checked,setChecked]=useState<boolean[]>([]),[message,setMessage]=useState('');
 const [engine,setEngine]=useState<Engine|null>(null),[retry,setRetry]=useState(0),[seconds,setSeconds]=useState(0),[ack,setAck]=useState(false);
 const [learn,setLearn]=useState(true);
 useEffect(()=>{let active=true;setConsent(false);setEnabled(null);setError('');request<Engine>('/ai/status').then(r=>{if(active){setEngine(r);setEnabled(r.enabled)}}).catch(()=>{if(active){setEnabled(false);setError('No se pudo consultar el motor de IA.')}});return()=>{active=false}},[request,retry]);
 useEffect(()=>{onPending(busy||!!result||files.length>0)},[busy,result,files,onPending]);
 useEffect(()=>{if(!busy)return;setSeconds(0);const timer=window.setInterval(()=>setSeconds(t=>t+1),1000);return()=>window.clearInterval(timer)},[busy]);
 const reviewedSubtotal=result&&result.items.length&&result.items.every(valid)?result.items.reduce((sum,i)=>sum+BigInt(i.quantity!)*BigInt(i.baseUnitPrice!),0n):null;
 const mismatch=!!result&&result.writtenSubtotal!=null&&reviewedSubtotal!==null&&BigInt(result.writtenSubtotal)!==reviewedSubtotal;
 useEffect(()=>setAck(false),[result]);
 const reset=()=>{setResult(null);setChecked([]);setMessage('');setConsent(false);setError('')};
 function add(newFiles:File[]){
   const next=[...files,...newFiles];reset();
   if(next.length>10||next.some(f=>!f.size||f.size>MAX_FILE)||next.reduce((n,f)=>n+f.size,0)>MAX_TOTAL){setError('Selecciona máximo 10 archivos, 10 MB por archivo y 20 MB en total.');return}
   setFiles(next)
 }
 function move(i:number,d:number){reset();setFiles(old=>{const next=[...old];[next[i],next[i+d]]=[next[i+d],next[i]];return next})}
 async function extract(){
   if(!enabled||!consent||!files.length||busy)return;
   setError('');setMessage('');setResult(null);setChecked([]);setBusy(true);
   try{const body=new FormData();for(const file of files)body.append('files',file);body.append('useMemory',String(learn));body.append('confirm','true');body.append('catalogStyle',String(!!catalogAvailable&&catalogStyle));
   const r=await request<Result>('/ai/extract',{method:'POST',body});setResult({...r,items:r.items.map(i=>({...i,initial:i.description}))});setChecked(r.items.map(()=>false))}
   catch(e){setError((e as Error).message)}finally{setBusy(false)}
 }
 function update(i:number,patch:Partial<Item>){setResult(r=>r&&({...r,items:r.items.map((item,j)=>i===j?{...item,...patch}:item)}));setChecked(old=>old.map((v,j)=>j===i?false:v))}
 function remove(i:number){setResult(r=>r&&({...r,items:r.items.filter((_,j)=>i!==j)}));setChecked(old=>old.filter((_,j)=>i!==j))}
 async function apply(){
   if((mismatch&&!ack)||!result||!result.items.length||result.items.length>capacity||result.items.some((i,j)=>!valid(i)||!checked[j]))return;
   let feedback='';
   if(learn){
     setBusy(true);
     try{
       const r=await request<{added:number}>('/ai/memory',{method:'POST',body:JSON.stringify(result.items.map(i=>({before:i.initial,after:i.description})))});
       feedback=' Ejemplos guardados: '+r.added+'.';
     }catch{feedback=' La memoria no se pudo actualizar.'}finally{setBusy(false)}
   }
   onApply(result.items.map(i=>({description:i.description.trim(),quantity:i.quantity!,baseUnitPrice:i.baseUnitPrice!,commissionRate:''})));
   setMessage(result.items.length+' partidas agregadas. Ya puedes asignar comisiones y revisar el total.'+feedback);
   setResult(null);setChecked([]);setFiles([]);setConsent(false)
 }
 return <section id="digitalizar" className="panel ai-box">
  <div className="section-head"><div><h2><Icon name="scan"/> Digitalizar con IA</h2><p>Ordena las hojas y revisa las partidas antes de agregarlas.</p></div><span className={'chip '+(enabled?'approved':'pending')}>{enabled===null?'Comprobando…':'OpenAI'+' · '+(enabled?engine?.model:'Sin configurar')}</span></div>
  {enabled===false&&<div className="notice">{engine?.message} <button type="button" className="secondary small" onClick={()=>setRetry(n=>n+1)}>Volver a comprobar</button></div>}
  {error&&<p className="error" role="alert">{error}</p>}{message&&<p className="success" role="status">{message}</p>}
  <div className="ai-upload"><label>Archivos (PDF, JPG, PNG, WEBP)<input type="file" multiple accept=".pdf,.jpg,.jpeg,.png,.webp" disabled={busy||!!result} onChange={e=>{add(Array.from(e.target.files||[]));e.target.value=''}}/></label><small>Hasta 10 archivos, 20 páginas y 20 MB en total.</small></div>
  {files.length>0&&<ol className="ai-files">{files.map((f,i)=><li key={i}><span>{f.name} <small>{(f.size/1024/1024).toFixed(2)} MB</small></span><div className="actions"><button type="button" className="secondary small" disabled={busy||!!result||i===0} onClick={()=>move(i,-1)} aria-label="Subir archivo">↑</button><button type="button" className="secondary small" disabled={busy||!!result||i===files.length-1} onClick={()=>move(i,1)} aria-label="Bajar archivo">↓</button><button type="button" className="danger small" disabled={busy||!!result} onClick={()=>{reset();setFiles(old=>old.filter((_,j)=>j!==i))}}>Quitar</button></div></li>)}</ol>}
  {!result&&engine&&engine.provider!=='disabled'&&<><label className="ai-check"><input type="checkbox" checked={learn} disabled={busy} onChange={e=>{setLearn(e.target.checked);setConsent(false)}}/>Usar la memoria de GH STAND. OpenAI recibirá hasta 7 ejemplos de estilo. Al agregar partidas se guardarán sus descripciones verificadas y correcciones en MongoDB para futuras lecturas. Evita datos privados en el texto.</label>{catalogAvailable&&<label className='ai-check'><input type='checkbox' checked={catalogStyle} disabled={busy} onChange={e=>{setCatalogStyle(e.target.checked);setConsent(false)}}/>Usar hasta 5 descripciones recientes del catálogo como ejemplos de estilo (se enviarán a OpenAI, sin sus campos de precio).</label>}<label className="ai-check"><input type="checkbox" checked={consent} disabled={busy||!files.length} onChange={e=>setConsent(e.target.checked)}/> Autorizo enviar estos archivos a OpenAI. El uso de la API puede generar cargos.</label><button type="button" className="primary" disabled={!enabled||!consent||!files.length||busy} onClick={extract}>{busy?'Leyendo documentos…':'Extraer partidas con IA'}</button>{busy&&<p role="status" className="muted">Leyendo las hojas · {Math.floor(seconds/60)} min {seconds%60} s. Mantén esta pantalla abierta.</p>}</>}
  {result&&<div className="ai-review"><fieldset disabled={busy} style={{border:0,padding:0,minWidth:0}}>
    <div className="section-head"><div><h3>Revisión de extracción</h3><p>{result.items.length} partidas · {checked.filter(Boolean).length} verificadas. Comprueba medidas, cantidades y valores.</p></div><button type="button" className="secondary" onClick={()=>{if(window.confirm("¿Descartar esta lectura y sus correcciones?"))reset()}}>Descartar extracción</button></div>
    {!!result.warnings.length&&<div className="notice"><strong>Observaciones de la IA</strong><ul>{result.warnings.map((w,i)=><li key={i}>{w}</li>)}</ul></div>}
    {result.writtenSubtotal!=null&&<div className={reviewedSubtotal===null?'notice':reviewedSubtotal===BigInt(result.writtenSubtotal)?'success':'notice'}><strong>Subtotal escrito: {cop(result.writtenSubtotal)}</strong>{reviewedSubtotal!==null&&<p>Subtotal de las partidas revisadas: {cop(reviewedSubtotal)} · {reviewedSubtotal===BigInt(result.writtenSubtotal)?'Coincide con el documento.':'No coincide con el documento. Comprueba los precios y cantidades.'}</p>}{reviewedSubtotal===null&&<p>Completa los campos pendientes para comparar.</p>}</div>}
    {!result.items.length&&<p className="notice">No se encontraron partidas. Prueba fotografías más claras o agrega los ítems manualmente.</p>}
    {!!result.items.length&&<div className="table-scroll"><table className="ai-table"><thead><tr><th>Descripción</th><th>Cantidad</th><th>Precio unitario base</th><th>Revisión</th><th/></tr></thead><tbody>{result.items.map((item,i)=><tr key={i}>
      <td><textarea rows={3} aria-label={'Descripción extraída '+(i+1)} value={item.description} onChange={e=>update(i,{description:e.target.value})}/>{item.warning&&<p className="ai-warning">{item.warning}</p>}</td>
      <td><input type="number" min={1} max={10000} step={1} placeholder="Indicar" aria-label={'Cantidad extraída '+(i+1)} value={item.quantity??''} onChange={e=>update(i,{quantity:numberOrNull(e.target.value)})}/>{item.quantityOrigin==='IMPLICIT_ONE'&&<small>Cantidad inicial: 1 por convención GH STAND.</small>}</td>
      <td><input type="number" min={0} max={100000000000} step={1} placeholder="Indicar" aria-label={'Precio extraído '+(i+1)} value={item.baseUnitPrice??''} onChange={e=>update(i,{baseUnitPrice:numberOrNull(e.target.value)})}/>{item.sourceLineTotal!=null&&<small>Total escrito: {cop(item.sourceLineTotal)}</small>}{item.sourceUnitPrice!=null&&<small>Unitario escrito: {cop(item.sourceUnitPrice)}</small>}{valid(item)&&<small>Total base: {cop(item.quantity!*item.baseUnitPrice!)}</small>}{valid(item)&&item.sourceLineTotal!=null&&(item.quantity! * item.baseUnitPrice!) !== item.sourceLineTotal&&<p className="ai-warning">El total difiere del documento.</p>}</td>
      <td><label className="ai-check"><input type="checkbox" disabled={!valid(item)} checked={checked[i]||false} onChange={e=>setChecked(old=>old.map((v,j)=>i===j?e.target.checked:v))}/> Verificada</label></td>
      <td><button type="button" className="danger small" onClick={()=>{if(window.confirm("¿Quitar esta partida de la lectura?"))remove(i)}} aria-label={'Descartar partida '+(i+1)}>×</button></td>
    </tr>)}</tbody></table></div>}
    {result.items.length>capacity&&<p className="error">Supera el límite de 500 partidas por cotización. Elimina algunas antes de importar.</p>}
    {mismatch&&<label className="ai-check notice"><input type="checkbox" checked={ack} onChange={e=>setAck(e.target.checked)}/>Comprobé el original y acepto la diferencia de subtotal.</label>}
    <button type="button" className="primary" disabled={(mismatch&&!ack)||!result.items.length||result.items.length>capacity||result.items.some((item,i)=>!valid(item)||!checked[i])} onClick={apply}>Agregar partidas verificadas</button>
    <p className="muted">Se agregarán al borrador, sin reemplazar las partidas existentes. Las comisiones empiezan en cero. Guarda el borrador para conservar los cambios.</p>
  </fieldset></div>}
 </section>
}
