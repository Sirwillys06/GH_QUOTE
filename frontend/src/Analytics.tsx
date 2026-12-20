import React,{useEffect,useState} from 'react';

type Money=string;
type Totals={count:number,approved:number,pending:number,rejected:number,quoted:Money,approvedAmount:Money,pendingAmount:Money,rejectedAmount:Money,approvedBase:Money,approvedVat:Money,approvedGross:Money,averageApproved:Money,approvalRate:number|null,projected:Money,approvedProjected:Money,payable:Money,paid:Money,cancelled:Money,approvedCommission:Money};
type Month={month:string,count:number,approved:number,quoted:Money,approvedAmount:Money};
type ClientRank={client:string,taxId:string,count:number,approved:number,quoted:Money,approvedAmount:Money};
type SellerRank={seller:string,count:number,approved:number,quoted:Money,approvedAmount:Money,projected:Money,approvedProjected:Money,payable:Money,paid:Money,cancelled:Money};
type Row={id:string,number:number|string,client:string,taxId:string,project:string,seller:string,issuedDate:string,status:string,commissionStatus:string,base:Money,commission:Money,subtotal:Money,vat:Money,total:Money,revision:boolean};
type Report={from:string,to:string,seller:string|null,generatedAt:string,rule:string,sellers:string[],totals:Totals,months:Month[],clients:ClientRank[],commercial:SellerRank[],rows:Row[]};
type Filters={from:string,to:string,seller:string};
type Props={request:<T>(path:string,options?:RequestInit)=>Promise<T>,mode:'dashboard'|'commissions',open:(id:string)=>void};
const currency=new Intl.NumberFormat('es-CO',{style:'currency',currency:'COP',maximumFractionDigits:0});
const money=(amount:Money)=>currency.format(BigInt(amount));
const count=(n:number)=>n.toLocaleString('es-CO');
const dateLabel=(s:string)=>s.split('-').reverse().join('/');
const statusLabels:Record<string,string>={APPROVED:'Aprobada',PENDING:'Pendiente',REJECTED:'No aprobada',PROJECTED:'Proyectada',PAYABLE:'Por pagar',PAID:'Pagada',CANCELLED:'Cancelada',NONE:'Sin comisión'};
const sellerName=(s:string)=>s||'GH STAND';
function todayBogota(){
 const p=new Intl.DateTimeFormat('en-CA',{timeZone:'America/Bogota',year:'numeric',month:'2-digit',day:'2-digit'}).formatToParts(new Date());
 return ['year','month','day'].map(k=>p.find(x=>x.type===k)!.value).join('-');
}
function period(kind:'month'|'quarter'|'year'):Filters{
 const today=todayBogota(),[year,month]=today.split('-');const start=kind==='year'?'01':kind==='quarter'?String(Math.floor((Number(month)-1)/3)*3+1).padStart(2,'0'):month;
 return {from:year+'-'+start+'-01',to:today,seller:'all'};
}
function query(f:Filters){const p=new URLSearchParams({from:f.from,to:f.to});if(f.seller!=='all')p.set('seller',f.seller.slice(2));return p.toString()}
function commissionState(row:Row){
 if(BigInt(row.commission)===0n)return 'NONE';
 if(row.status==='REJECTED')return 'CANCELLED';
 if(row.status==='PENDING')return 'PROJECTED';
 if(row.commissionStatus==='PAID'||row.commissionStatus==='PAYABLE')return row.commissionStatus;
 return 'APPROVED_PROJECTED';
}
const commissionLabel=(state:string)=>state==='APPROVED_PROJECTED'?'Aprobada sin liquidar':statusLabels[state]||state;
function Kpi({label,value,detail,accent=false}:{label:string,value:string,detail?:string,accent?:boolean}){
 return <article className={'panel kpi analytics-kpi'+(accent?' analytics-highlight':'')}><span>{label}</span><strong title={value}>{value}</strong>{detail&&<small>{detail}</small>}</article>
}
function MonthChart({months}:{months:Month[]}){
 const max=Math.max(1,...months.map(m=>Number(m.quoted)));
 const monthLabel=(m:string)=>new Date(m+'-01T12:00:00Z').toLocaleDateString('es-CO',{month:'short',year:'2-digit',timeZone:'UTC'});
 return <section className="panel"><div className="section-head"><div><h2>Evolución comercial por mes</h2><p>Oportunidades emitidas · COP antes de IVA</p></div><div className="analytics-legend"><span><i className="legend-gold"/>Cotizado</span><span><i className="legend-dark"/>Aprobado</span></div></div>
 <div className="chart-scroll"><div className="month-chart" style={{gridTemplateColumns:`repeat(${months.length},minmax(58px,1fr))`}}>
 {months.map(m=><div className="month-group" key={m.month}><div className="month-bars" aria-label={monthLabel(m.month)+': cotizado '+money(m.quoted)+', aprobado '+money(m.approvedAmount)}><div className="month-bar quoted" title={money(m.quoted)} style={{height:(Number(m.quoted)/max*100)+'%'}}/><div className="month-bar approved" title={money(m.approvedAmount)} style={{height:(Number(m.approvedAmount)/max*100)+'%'}}/></div><small>{monthLabel(m.month)}</small></div>)}</div></div>
 <details className="analytics-details"><summary>Ver cifras mensuales</summary><div className="table-scroll"><table><thead><tr><th>Mes</th><th>Emitidas</th><th>Aprobadas</th><th>Cotizado</th><th>Aprobado</th></tr></thead><tbody>{months.map(m=><tr key={m.month}><td>{monthLabel(m.month)}</td><td>{m.count}</td><td>{m.approved}</td><td>{money(m.quoted)}</td><td>{money(m.approvedAmount)}</td></tr>)}</tbody></table></div></details></section>
}
function StatusBreakdown({t}:{t:Totals}){
 const rows:[string,number,string,Money][]=[['Aprobadas',t.approved,'approved',t.approvedAmount],['Pendientes',t.pending,'pending',t.pendingAmount],['No aprobadas',t.rejected,'rejected',t.rejectedAmount]];
 return <section className="panel"><h2>Estado de las oportunidades</h2><div className="analytics-statusbar" role="img" aria-label={rows.map(r=>r[0]+' '+r[1]).join(', ')}>{rows.map(([label,n,cls])=><span key={label} className={cls} style={{width:(t.count?n/t.count*100:0)+'%'}}/>)}</div><div className="analytics-statuslist">{rows.map(([label,n,cls,amount])=><div key={label}><span className={'chip '+cls}>{label}</span><strong>{n}</strong><span>{money(amount)}</span></div>)}</div></section>
}
function ClientTable({clients}:{clients:ClientRank[]}){
 return <section className="panel"><div className="section-head"><div><h2>Principales clientes</h2><p>Hasta 10 por valor aprobado, antes de IVA</p></div></div><div className="table-scroll"><table><thead><tr><th>Cliente</th><th>Oportunidades</th><th>Aprobadas</th><th>Valor aprobado</th></tr></thead><tbody>{clients.slice(0,10).map((c,i)=><tr key={c.taxId+i}><td><strong>{c.client}</strong><small>{c.taxId}</small></td><td>{c.count}</td><td>{c.approved}</td><td>{money(c.approvedAmount)}</td></tr>)}</tbody></table></div>{!clients.length&&<p className="empty">No hay clientes en este período.</p>}</section>
}
function SellerTable({rows}:{rows:SellerRank[]}){
 return <section className="panel"><h2>Comisiones por comercial</h2><div className="table-scroll"><table><thead><tr><th>Comercial</th><th>Proyectada</th><th>Aprobada sin liquidar</th><th>Por pagar</th><th>Pagada</th></tr></thead><tbody>{rows.map(r=><tr key={r.seller}><td><strong>{sellerName(r.seller)}</strong></td><td>{money(r.projected)}</td><td>{money(r.approvedProjected)}</td><td>{money(r.payable)}</td><td>{money(r.paid)}</td></tr>)}</tbody></table></div>{!rows.length&&<p className="empty">Sin datos para los filtros seleccionados.</p>}</section>
}
function OpportunityTable({rows,open,commissions}:{rows:Row[],open:(id:string)=>void,commissions:boolean}){
 const [page,setPage]=useState(0),[status,setStatus]=useState('ALL');
 useEffect(()=>{setPage(0);setStatus('ALL')},[rows,commissions]);
 const filtered=rows.filter(r=>!commissions?(status==='ALL'||r.status===status):BigInt(r.commission)>0n&&(status==='ALL'||commissionState(r)===status));
 const lastPage=Math.max(0,Math.ceil(filtered.length/20)-1),actual=Math.min(page,lastPage);
 return <section className="panel"><div className="section-head"><div><h2>{commissions?'Historial de comisiones':'Oportunidades del período'}</h2><p>{filtered.length} registros · Estado actual</p></div><select className="analytics-select" aria-label="Filtrar estado de la tabla" value={status} onChange={e=>{setStatus(e.target.value);setPage(0)}}><option value="ALL">Todos los estados</option>{(commissions?['PROJECTED','APPROVED_PROJECTED','PAYABLE','PAID','CANCELLED']:['APPROVED','PENDING','REJECTED']).map(s=><option value={s} key={s}>{commissionLabel(s)}</option>)}</select></div>
 <div className="table-scroll"><table><thead><tr><th>Cotización / emisión</th><th>Cliente / proyecto</th><th>Estado</th><th>{commissions?'Comisión COP':'Subtotal COP'}</th><th>Acciones</th></tr></thead><tbody>{filtered.slice(actual*20,actual*20+20).map(r=><tr key={r.id}><td><strong>COT-{r.number}</strong><small>{dateLabel(r.issuedDate)}{r.revision?' · Revisión':''}</small></td><td>{r.client}<small>{r.project}</small></td><td><span className={'chip '+(commissions?commissionState(r):r.status).toLowerCase()}>{commissions?commissionLabel(commissionState(r)):statusLabels[r.status]}</span></td><td>{money(commissions?r.commission:r.subtotal)}</td><td><button type="button" className="secondary small" onClick={()=>open(r.id)}>Ver detalle</button></td></tr>)}</tbody></table></div>{!filtered.length&&<p className="empty">No hay registros con estos filtros.</p>}{filtered.length>20&&<div className="analytics-pagination"><button className="secondary small" disabled={actual===0} onClick={()=>setPage(actual-1)}>Anterior</button><span>Página {actual+1} de {lastPage+1}</span><button className="secondary small" disabled={actual===lastPage} onClick={()=>setPage(actual+1)}>Siguiente</button></div>}</section>
}
export default function Analytics({request,mode,open}:Props){
 const [filters,setFilters]=useState<Filters>(()=>period('year')),[applied,setApplied]=useState<Filters>(()=>period('year')),[report,setReport]=useState<Report|null>(null),[busy,setBusy]=useState(true),[error,setError]=useState(''),[exporting,setExporting]=useState(''),[refresh,setRefresh]=useState(0);
 useEffect(()=>{let active=true;setBusy(true);setError('');request<Report>('/analytics?'+query(applied)).then(r=>{if(active){setReport(r);setBusy(false)}}).catch(e=>{if(active){setReport(null);setError((e as Error).message);setBusy(false)}});return()=>{active=false}},[applied,request,refresh]);
 const quick=(kind:'month'|'quarter'|'year')=>{const next={...period(kind),seller:filters.seller};setFilters(next);setApplied(next)};
 const download=async(format:'pdf'|'xlsx')=>{
  setExporting(format);setError('');
  try{
   const r=await fetch('/api/analytics/export/'+format+'?'+query(applied));
   if(!r.ok){let message='No se pudo descargar el reporte';try{message=(await r.json()).message||message}catch{}throw new Error(message)}
   const blob=await r.blob(),url=URL.createObjectURL(blob),a=document.createElement('a');a.href=url;a.download='GH-Reporte-'+applied.from+'-'+applied.to+'.'+format;document.body.append(a);a.click();a.remove();window.setTimeout(()=>URL.revokeObjectURL(url),1000);
  }catch(e){setError((e as Error).message)}finally{setExporting('')}
 };
 const t=report?.totals,commissions=mode==='commissions';
 const changed=JSON.stringify(filters)!==JSON.stringify(applied);
 return <div className="analytics">
  <section className="panel analytics-filter"><div className="section-head"><div><h2>{commissions?'Seguimiento de comisiones':'Rendimiento comercial'}</h2><p>Consulta por fecha de emisión. Todos los importes internos son COP.</p></div><div className="actions"><button className="secondary small" aria-pressed={applied.from===period('month').from&&applied.to===todayBogota()} onClick={()=>quick('month')}>Este mes</button><button className="secondary small" aria-pressed={applied.from===period('quarter').from&&applied.to===todayBogota()} onClick={()=>quick('quarter')}>Este trimestre</button><button className="secondary small" aria-pressed={applied.from===period('year').from&&applied.to===todayBogota()} onClick={()=>quick('year')}>Este año</button></div></div>
  <form className="analytics-filtergrid" onSubmit={e=>{e.preventDefault();if(filters.from>filters.to){setError('La fecha inicial no puede ser posterior a la final');return}setApplied({...filters})}}>
   <label>Desde<input type="date" value={filters.from} required onChange={e=>setFilters({...filters,from:e.target.value})}/></label><label>Hasta<input type="date" value={filters.to} required min={filters.from} onChange={e=>setFilters({...filters,to:e.target.value})}/></label>
   {report?.sellers.some(Boolean)&&<label>Comercial histórico<select value={filters.seller} onChange={e=>setFilters({...filters,seller:e.target.value})}><option value="all">Todos</option>{report?.sellers.map(x=><option key={x} value={'s:'+x}>{sellerName(x)}</option>)}</select></label>}
   <button className="primary" disabled={busy}>Aplicar filtros</button></form>
  <div className="actions analytics-export"><button className="secondary small" disabled={busy||!report||!!exporting||changed} onClick={()=>download('xlsx')}>{exporting==='xlsx'?'Preparando…':'Exportar Excel'}</button><button className="secondary small" disabled={busy||!report||!!exporting||changed} onClick={()=>download('pdf')}>{exporting==='pdf'?'Preparando…':'Exportar PDF'}</button><button className="secondary small" disabled={busy} onClick={()=>setRefresh(r=>r+1)}>Actualizar</button>{changed&&<small>Aplica los filtros antes de exportar.</small>}</div>
  </section>
  {error&&<div className="error" role="alert">{error}</div>}{busy&&<section className="panel" role="status">Calculando indicadores…</section>}
  {!busy&&report&&t&&<><p className="analytics-period">{dateLabel(report.from)} — {dateLabel(report.to)} · {report.seller===null?'Todos los comerciales':sellerName(report.seller)} · {count(t.count)} oportunidades</p>
  {!commissions?<><div className="kpi-grid analytics-kpis"><Kpi label="Total cotizado" value={money(t.quoted)} detail={count(t.count)+' oportunidades · sin IVA'}/><Kpi label="Valor aprobado" value={money(t.approvedAmount)} detail={count(t.approved)+' aprobadas · sin IVA'} accent/><Kpi label="Tasa de aprobación" value={t.approvalRate===null?'—':t.approvalRate.toLocaleString('es-CO',{maximumFractionDigits:1})+'%'} detail="Aprobadas / todas las emitidas"/><Kpi label="Ticket promedio aprobado" value={t.approved?money(t.averageApproved):'—'} detail="Antes de IVA"/><Kpi label="Valor pendiente" value={money(t.pendingAmount)} detail={count(t.pending)+' por aprobar · sin IVA'}/><Kpi label="Comisiones aprobadas" value={money(t.approvedCommission)} detail="Incluye pendientes de liquidación y pagadas"/><Kpi label="IVA aprobado" value={money(t.approvedVat)} detail="Impuesto de propuestas aprobadas"/><Kpi label="Total aprobado con IVA" value={money(t.approvedGross)} detail="No equivale a dinero recibido"/></div>
  <MonthChart months={report.months}/><div className="two-col"><StatusBreakdown t={t}/><section className="panel"><h2>Composición del valor aprobado</h2><div className="totals"><div><span>Valor base GH STAND</span><strong>{money(t.approvedBase)}</strong></div><div><span>Comisión comercial</span><strong>{money(t.approvedCommission)}</strong></div><div><span>IVA</span><strong>{money(t.approvedVat)}</strong></div><div className="grand"><span>Total aprobado</span><strong>{money(t.approvedGross)}</strong></div></div><p className="muted">El valor base no equivale a utilidad neta. No descuenta costos de ejecución.</p></section></div><ClientTable clients={report.clients}/></>:<><div className="kpi-grid analytics-kpis"><Kpi label="Proyectadas" value={money(t.projected)} detail="Cotizaciones pendientes"/><Kpi label="Aprobadas sin liquidar" value={money(t.approvedProjected)} detail="Aprobadas, aún no marcadas por pagar"/><Kpi label="Por pagar" value={money(t.payable)} accent detail="Comisiones marcadas por pagar"/><Kpi label="Pagadas" value={money(t.paid)} detail="Estado pagado registrado"/><Kpi label="Total aprobado" value={money(t.approvedCommission)} detail="Sin liquidar + por pagar + pagadas"/><Kpi label="Canceladas" value={money(t.cancelled)} detail="Propuestas no aprobadas"/></div>{report.sellers.some(Boolean)&&<SellerTable rows={report.commercial}/>}</>}
  <OpportunityTable rows={report.rows} open={open} commissions={commissions}/>
  <details className="panel analytics-details"><summary>Cómo se calculan los indicadores</summary><p>{report.rule} No es un histórico de estados al cierre de cada mes ni un registro de pagos por fecha. Las revisiones no suman dos oportunidades. Los duplicados independientes sí cuentan por separado una vez emitidos.</p><p>Los datos corresponden al momento de consulta. Las exportaciones recalculan con los filtros aplicados en el momento de descarga.</p></details>
  </>}
 </div>
}
