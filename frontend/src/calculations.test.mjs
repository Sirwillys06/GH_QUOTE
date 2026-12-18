import {test} from 'node:test';
import assert from 'node:assert/strict';
import {calculate,calcLine,parseRate} from './calculations.mjs';
test('comisión, IVA y anticipo',()=>assert.deepEqual(calculate([{quantity:2,baseUnitPrice:500000,commissionRate:'0,10'}],'0,19','0,60'),{base:1000000,commission:100000,subtotal:1100000,vat:209000,total:1309000,advance:785400,balance:523600}));
test('cero y redondeo por unidad',()=>{assert.equal(calcLine({quantity:1,baseUnitPrice:100,commissionRate:''}).commissionTotal,0);assert.equal(calcLine({quantity:3,baseUnitPrice:15,commissionRate:'0.1'}).saleTotal,51);});
test('valores inválidos',()=>{for(const r of ['10','-0,1','abc'])assert.throws(()=>parseRate(r));});
