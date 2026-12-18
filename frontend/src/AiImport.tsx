import {useEffect,useState} from 'react';

type Item={description:string,quantity:number|null,baseUnitPrice:number|null,evidence:string,warning:string,quantityOrigin?:string,sourceLineTotal?:number|null,sourceUnitPrice?:number|null};
type Result={items:Item[],warnings:string[],writtenSubtotal?:number|null};
type Line={description:string,quantity:number,baseUnitPrice:number,commissionRate:string};
type Props={request:<T>(path:string,options?:RequestInit)=>Promise<T>,onApply:(items:Line[])=>void,capacity:number,catalogAvailable?:boolean};
const MAX_FILE=10*1024*1024,MAX_TOTAL=20*1024*1024;
const valid=(i:Item)=>i.description.trim().length>0&&i.description.length<=10000&&i.quantity!==null&&Number.isInteger(i.quantity)&&i.quantity>=1&&i.quantity<=10000&&i.baseUnitPrice!==null&&Number.isSafeInteger(i.baseUnitPrice)&&i.baseUnitPrice>=0&&i.baseUnitPrice<=100000000000;
const numberOrNull=(s:string)=>s.trim()===''?null:Number(s);
const cop=(n:number|bigint)=>new Intl.NumberFormat('es-CO',{style:'currency',currency:'COP',maximumFractionDigits:0}).format(n);

export default function AiImport({request,onApply,capacity,catalogAvailable}:Props){
 const [enabled,setEnabled]=useState<boolean|null>(null),[files,setFiles]=useState<File[]>([]),[consent,setConsent]=useState(false),[catalogStyle,setCatalogStyle]=useState(false),[busy,setBusy]=useState(false),[error,setError]=useState(''),[result,setResult]=useState<Result|null>(null),[checked,setChecked]=useState<boolean[]>([]),[message,setMessage]=useState('');
 useEffect(()=>{let active=true;request<{enabled:boolean}>('/ai/status').then(r=>{if(active)setEnabled(r.enabled)}).catch(()=>{if(active)setError('No se pudo consultar la disponibilidad de la IA.')});return()=>{active=false}},[request]);
 const reviewedSubtotal=result&&result.items.length&&result.items.every(valid)?result.items.reduce((sum,i)=>sum+BigInt(i.quantity!)*BigInt(i.baseUnitPrice!),0n):null;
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
   const body=new FormData();files.forEach(f=>body.append('files',f));body.append('confirm','true');body.append('catalogStyle',String(!!catalogAvailable&&catalogStyle));
   try{const r=await request<Result>('/ai/extract',{method:'POST',body});setResult(r);setChecked(r.items.map(()=>false))}
   catch(e){setError((e as Error).message)}finally{setBusy(false)}
 }
 function update(i:number,patch:Partial<Item>){setResult(r=>r&&({...r,items:r.items.map((item,j)=>i===j?{...item,...patch}:item)}));setChecked(old=>old.map((v,j)=>j===i?false:v))}
 function remove(i:number){setResult(r=>r&&({...r,items:r.items.filter((_,j)=>i!==j)}));setChecked(old=>old.filter((_,j)=>i!==j))}
 function apply(){
   if(!result||!result.items.length||result.items.length>capacity||result.items.some((i,j)=>!valid(i)||!checked[j]))return;
   onApply(result.items.map(i=>({description:i.description.trim(),quantity:i.quantity!,baseUnitPrice:i.baseUnitPrice!,commissionRate:''})));
   setMessage(result.items.length+' partidas agregadas. Ya puedes asignar comisiones y revisar el total.');
   setResult(null);setChecked([]);setFiles([]);setConsent(false)
 }
 return <section id="digitalizar" className="panel ai-box">
  <div className="section-head"><div><h2>Digitalizar cotización con IA</h2><p>Sube tus cotizaciones manuscritas: la IA extrae los valores y redacta las partidas con lenguaje técnico-comercial.</p></div><span className="internal">{enabled===true?'IA disponible':enabled===false?'Sin configurar':'Consultando…'}</span></div>
  {enabled===false&&<p className="notice">Configura OPENAI_API_KEY en el archivo .env, carga las variables y reinicia el backend. Puedes seguir cotizando manualmente.</p>}
  {error&&<p className="error" role="alert">{error}</p>}{message&&<p className="success" role="status">{message}</p>}
  <div className="ai-upload"><label>Archivos (PDF, JPG, PNG, WEBP)<input type="file" multiple accept=".pdf,.jpg,.jpeg,.png,.webp" disabled={busy||!!result} onChange={e=>{add(Array.from(e.target.files||[]));e.target.value=''}}/></label><small>Hasta 10 archivos, 20 páginas y 20 MB en total.</small></div>
  {files.length>0&&<ol className="ai-files">{files.map((f,i)=><li key={i}><span>{f.name} <small>{(f.size/1024/1024).toFixed(2)} MB</small></span><div className="actions"><button type="button" className="secondary small" disabled={busy||!!result||i===0} onClick={()=>move(i,-1)} aria-label="Subir archivo">↑</button><button type="button" className="secondary small" disabled={busy||!!result||i===files.length-1} onClick={()=>move(i,1)} aria-label="Bajar archivo">↓</button><button type="button" className="danger small" disabled={busy||!!result} onClick={()=>{reset();setFiles(old=>old.filter((_,j)=>j!==i))}}>Quitar</button></div></li>)}</ol>}
  {!result&&<>{catalogAvailable&&<label className='ai-check'><input type='checkbox' checked={catalogStyle} disabled={busy} onChange={e=>{setCatalogStyle(e.target.checked);setConsent(false)}}/>Usar hasta 5 descripciones recientes del catálogo como ejemplos de estilo (se enviarán junto con los archivos a OpenAI, sin sus campos de precio).</label>}<label className="ai-check"><input type="checkbox" checked={consent} disabled={busy||!files.length} onChange={e=>setConsent(e.target.checked)}/> Autorizo enviar estos archivos a OpenAI para extraer las partidas. El uso de la API puede generar cargos.</label><button type="button" className="primary" disabled={!enabled||!consent||!files.length||busy} onClick={extract}>{busy?'Leyendo documentos…':'Extraer partidas con IA'}</button>{busy&&<p role="status" className="muted">Procesando las hojas. Puede tardar varios minutos; no cierres esta pantalla.</p>}</>}
  {result&&<div className="ai-review">
    <div className="section-head"><div><h3>Revisión de extracción</h3><p>{result.items.length} partidas · {checked.filter(Boolean).length} verificadas. Compara cada una con el original.</p></div><button type="button" className="secondary" onClick={reset}>Descartar extracción</button></div>
    {!!result.warnings.length&&<div className="notice"><strong>Observaciones de la IA</strong><ul>{result.warnings.map((w,i)=><li key={i}>{w}</li>)}</ul></div>}
    {result.writtenSubtotal!=null&&<div className={reviewedSubtotal===null?'notice':reviewedSubtotal===BigInt(result.writtenSubtotal)?'success':'notice'}><strong>Subtotal escrito: {cop(result.writtenSubtotal)}</strong>{reviewedSubtotal!==null&&<p>Subtotal de las partidas revisadas: {cop(reviewedSubtotal)} · {reviewedSubtotal===BigInt(result.writtenSubtotal)?'Coincide con el documento.':'No coincide con el documento. Comprueba los precios y cantidades.'}</p>}{reviewedSubtotal===null&&<p>Completa los campos pendientes para comparar.</p>}</div>}
    {!result.items.length&&<p className="notice">No se encontraron partidas. Prueba fotografías más claras o agrega los ítems manualmente.</p>}
    {!!result.items.length&&<div className="table-scroll"><table className="ai-table"><thead><tr><th>Partida / origen</th><th>Cantidad</th><th>Precio unitario base</th><th>Revisión</th><th/></tr></thead><tbody>{result.items.map((item,i)=><tr key={i}>
      <td><textarea rows={3} aria-label={'Descripción extraída '+(i+1)} value={item.description} onChange={e=>update(i,{description:e.target.value})}/><small>Original: {item.evidence}</small>{item.warning&&<p className="ai-warning">{item.warning}</p>}</td>
      <td><input type="number" min={1} max={10000} step={1} placeholder="Indicar" aria-label={'Cantidad extraída '+(i+1)} value={item.quantity??''} onChange={e=>update(i,{quantity:numberOrNull(e.target.value)})}/>{item.quantityOrigin==='IMPLICIT_ONE'&&<small>Cantidad inicial: 1 por convención GH STAND.</small>}</td>
      <td><input type="number" min={0} max={100000000000} step={1} placeholder="Indicar" aria-label={'Precio extraído '+(i+1)} value={item.baseUnitPrice??''} onChange={e=>update(i,{baseUnitPrice:numberOrNull(e.target.value)})}/>{item.sourceLineTotal!=null&&<small>Total escrito: {cop(item.sourceLineTotal)}</small>}{item.sourceUnitPrice!=null&&<small>Unitario escrito: {cop(item.sourceUnitPrice)}</small>}{valid(item)&&<small>Total base: {cop(item.quantity!*item.baseUnitPrice!)}</small>}{valid(item)&&item.sourceLineTotal!=null&&(item.quantity! * item.baseUnitPrice!) !== item.sourceLineTotal&&<p className="ai-warning">El total difiere del documento.</p>}</td>
      <td><label className="ai-check"><input type="checkbox" disabled={!valid(item)} checked={checked[i]||false} onChange={e=>setChecked(old=>old.map((v,j)=>i===j?e.target.checked:v))}/> Verificada</label></td>
      <td><button type="button" className="danger small" onClick={()=>remove(i)} aria-label={'Descartar partida '+(i+1)}>×</button></td>
    </tr>)}</tbody></table></div>}
    {result.items.length>capacity&&<p className="error">Supera el límite de 500 partidas por cotización. Elimina algunas antes de importar.</p>}
    <button type="button" className="primary" disabled={!result.items.length||result.items.length>capacity||result.items.some((item,i)=>!valid(item)||!checked[i])} onClick={apply}>Agregar partidas verificadas</button>
    <p className="muted">Se agregarán al borrador, sin reemplazar las partidas existentes. Las comisiones empiezan en cero. Guarda el borrador para conservar los cambios.</p>
  </div>}
 </section>
}
