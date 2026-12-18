// Cálculo de previsualización en COP; el backend es la fuente definitiva.
export function parseRate(value) {
  const raw=String(value??'').trim().replace(',','.');
  if(!raw)return 0n;
  if(!/^\d+(\.\d{1,6})?$/.test(raw))throw new Error('Usa tasa decimal entre 0 y 1 (ej. 0,10)');
  const [whole,frac='']=raw.split('.');
  const micros=BigInt(whole)*1000000n+BigInt(frac.padEnd(6,'0'));
  if(micros>1000000n)throw new Error('Tasa máxima: 1 (100%)');
  return micros;
}
export const calcLine = ({quantity,baseUnitPrice,commissionRate})=>{
  if(!Number.isSafeInteger(quantity)||quantity<1||quantity>10000||!Number.isSafeInteger(baseUnitPrice)||baseUnitPrice<0||baseUnitPrice>100000000000)throw new Error('Cantidad o precio inválido');
  const price=BigInt(baseUnitPrice),qty=BigInt(quantity),r=parseRate(commissionRate);
  const commissionUnit=(price*r+500000n)/1000000n;
  const saleUnitPrice=price+commissionUnit;
  return {commissionUnit:Number(commissionUnit),saleUnitPrice:Number(saleUnitPrice),baseTotal:Number(price*qty),commissionTotal:Number(commissionUnit*qty),saleTotal:Number(saleUnitPrice*qty)};
};
export function calculate(items,vatRate,advanceRate) {
  let base=0n,commission=0n,subtotal=0n;
  for(const item of items){const i=calcLine(item);base+=BigInt(i.baseTotal);commission+=BigInt(i.commissionTotal);subtotal+=BigInt(i.saleTotal);}
  if(subtotal>900000000000000n) throw new Error('Subtotal excede el límite permitido');
  const vat=(subtotal*parseRate(vatRate)+500000n)/1000000n,total=subtotal+vat,advance=(total*parseRate(advanceRate)+500000n)/1000000n;
  return {base:Number(base),commission:Number(commission),subtotal:Number(subtotal),vat:Number(vat),total:Number(total),advance:Number(advance),balance:Number(total-advance)};
}
