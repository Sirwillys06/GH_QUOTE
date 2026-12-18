import test from 'node:test';
import assert from 'node:assert/strict';
import {commercial,displayMoney,exchangeRate} from './presentation.mjs';
const rows=[{description:'Pared de fondo',quantity:1,saleUnitPrice:4400000},{description:'Poltronas',quantity:3,saleUnitPrice:333333}];
const opts={currency:'USD',exchangeRate:'4000',unified:false,unifiedTitle:''};
test('USD redondeado por unidad, totales y anticipo exactos',()=>{
 const c=commercial(rows,'0,19','0,70',opts);
 assert.equal(c.rows[0].unit,110000n);
 assert.equal(c.rows[1].unit,8333n);
 assert.equal(c.subtotal,134999n);
 assert.equal(c.total,160649n);
 assert.equal(c.advance+c.balance,c.total);
 assert.equal(displayMoney(c.total,'USD'),'USD 1,606.49');
});
test('unificar conserva el mismo valor y componentes',()=>{
 const d=commercial(rows,'0.19','0.70',opts);
 const u=commercial(rows,'0.19','0.70',{...opts,unified:true});
 assert.equal(u.total,d.total);
 assert.deepEqual(u.components,['Pared de fondo','3 × Poltronas']);
 assert.equal(u.rows.length,1);
 assert.equal(u.rows[0].quantity,1);
 assert.equal(u.rows[0].total,d.subtotal);
 assert.equal(rows.length,2);
});
test('COP anterior y tasa inválida',()=>{
 const c=commercial(rows,'0,19','0,70',null);
 assert.equal(c.total,6425999n);
 assert.equal(exchangeRate('4000,25'),40002500n);
 assert.throws(()=>exchangeRate(''));
 assert.throws(()=>exchangeRate('0'));
 assert.throws(()=>exchangeRate('4.000,00'));
});
