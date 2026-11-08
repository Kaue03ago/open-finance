import {afterEach,expect,test,vi} from 'vitest';
import {act,cleanup,fireEvent,render,screen,waitFor} from '@testing-library/react';
import {App} from './main';

afterEach(()=>{cleanup();vi.unstubAllGlobals()});
const report=(bank:string)=>({bill:{id:`bill-${bank}`,totalAmount:50,currency:'BRL'},exportTotal:50,exportDifference:0,warnings:[],transactions:[],exportTransactions:[{id:`tx-${bank}`,item:`Compra ${bank}`,description:'',date:'2026-11-01',amount:50,currency:'BRL',status:'POSTED'}]});

function fixtures(slowA?:Promise<unknown>,failA=false){
 return vi.fn(async(input:RequestInfo|URL)=>{
  const path=String(input);
  let body:unknown;
  if(path==='/api/v1/connections')body=[{id:'a',name:'Banco A'},{id:'b',name:'Banco B'}];
  else {
   const bank=path.includes('/connections/a/')?'A':'B';
   if(failA&&bank==='A')return {ok:false,status:502,json:async()=>({message:'Banco indisponível'})};
   if(path.endsWith('/cards'))body=[{id:`card-${bank}`,name:`Cartão ${bank}`,currency:'BRL',balance:50}];
   else if(path.endsWith('/bills'))body=[{id:`bill-${bank}`,dueDate:'2026-11-10',totalAmount:50,currency:'BRL'}];
   else if(path.endsWith('/transactions'))body=bank==='A'&&slowA?await slowA:report(bank);
   else throw Error(`Unexpected fixture request: ${path}`);
  }
  return {ok:true,json:async()=>body};
 });
}

test('switch bank clears prior selections and ignores a late response from the old bank',async()=>{
 let resolveA!:(value:unknown)=>void;
 const slowA=new Promise(resolve=>{resolveA=resolve});
 const fetchMock=fixtures(slowA);vi.stubGlobal('fetch',fetchMock);
 render(<App/>);
 await waitFor(()=>expect(fetchMock.mock.calls.some(([url])=>String(url).endsWith('/bill-A/transactions'))).toBe(true));
 fireEvent.change(screen.getByRole('combobox',{name:'Banco'}),{target:{value:'b'}});
 await screen.findByText('Compra B');
 await act(async()=>{resolveA(report('A'));await slowA});
 expect(screen.queryByText('Compra A')).toBeNull();
 expect(screen.queryByRole('option',{name:'Cartão A'})).toBeNull();
 expect(screen.getByRole('option',{name:'Cartão B'})).toBeTruthy();
 expect(fetchMock.mock.calls.some(([url])=>String(url).includes('/connections/b/bills/bill-A'))).toBe(false);
});

test('failure in one bank still permits choosing another',async()=>{
 vi.stubGlobal('fetch',fixtures(undefined,true));render(<App/>);
 await screen.findByRole('alert');
 fireEvent.change(screen.getByRole('combobox',{name:'Banco'}),{target:{value:'b'}});
 await screen.findByText('Compra B');
 expect(screen.queryByRole('alert')).toBeNull();
});
