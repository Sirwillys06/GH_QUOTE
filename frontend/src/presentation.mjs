import {parseRate} from './calculations.mjs';
export const defaultPresentation=()=>({currency:'COP',exchangeRate:'',unified:false,unifiedTitle:''});
const round=(n,d)=>(n*2n+d)/(2n*d);
export function exchangeRate(value){
  const raw=String(value??'').trim().replace(',','.');
  if(!/^\d{1,7}(\.\d{1,4})?$/.test(raw)) throw new Error('Indica la tasa de cambio en COP por 1 USD, sin separadores de miles.');
  const [whole,fraction='']=raw.split('.');
  const rate=BigInt(whole)*10000n+BigInt(fraction.padEnd(4,'0'));
  if(rate<10000n||rate>10000000000n)throw new Error('Tasa de cambio inválida (1 a 1.000.000 COP por USD).');
  return rate;
}
/**
 * @param {{quantity:number,description:string,saleUnitPrice:number}[]} items
 * @param {string|number} vatRate
 * @param {string|number} advanceRate
 * @param {{currency:string,exchangeRate:string,unified:boolean,unifiedTitle:string}|null|undefined} presentation
 */
export function commercial(items,vatRate,advanceRate,presentation){
  const p=presentation??defaultPresentation(),usd=p.currency==='USD';
  if(p.currency!=='USD'&&p.currency!=='COP')throw new Error('Moneda: COP o USD.');
  if(String(p.unifiedTitle??'').trim().length>500)throw new Error('Título unificado: máximo 500 caracteres.');
  const rate=usd?exchangeRate(p.exchangeRate):1n;
  let subtotal=0n;
  const detailed=items.map(i=>{
    if(!Number.isSafeInteger(i.quantity)||i.quantity<1||!Number.isSafeInteger(i.saleUnitPrice)||i.saleUnitPrice<0)throw new Error('Cantidad o precio inválido');
    const price=BigInt(i.saleUnitPrice);
    const unit=usd?round(price*1000000n,rate):price;
    const total=unit*BigInt(i.quantity);
    subtotal+=total;
    return {quantity:i.quantity,description:i.description,unit,total};
  });
  const rows=p.unified?[{quantity:1,description:String(p.unifiedTitle??'').trim()||'Servicio integral',unit:subtotal,total:subtotal}]:detailed;
  const components=p.unified?items.map(i=>(i.quantity===1?'':i.quantity+' × ')+i.description):[];
  const vat=round(subtotal*parseRate(vatRate),1000000n),total=subtotal+vat,advance=round(total*parseRate(advanceRate),1000000n);
  return {currency:p.currency,rows,components,subtotal,vat,total,advance,balance:total-advance};
}
export function displayMoney(amount,currency){
  const n=BigInt(amount);
  if(currency==='USD'){
    const whole=n/100n, cents=(n%100n).toString().padStart(2,'0');
    return 'USD '+new Intl.NumberFormat('en-US').format(whole)+'.'+cents;
  }
  return '$'+new Intl.NumberFormat('es-CO',{maximumFractionDigits:0}).format(n);
}
