import {afterEach,expect,test,vi} from 'vitest';
import {act,cleanup,fireEvent,render,screen,waitFor} from '@testing-library/react';
import {App} from './main';

afterEach(()=>{cleanup();vi.restoreAllMocks();vi.unstubAllGlobals()});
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


test('open preview is available without closed bills and keeps pending purchases visible',async()=>{
 const fetchMock=vi.fn(async(input:RequestInfo|URL)=>{
  const path=String(input);
  if(path.includes('/exports/snapshot-test'))return {ok:true,blob:async()=>new Blob(['fixture'])};
  const body=path==='/api/v1/connections'?[{id:'a',name:'Banco A'}]:path.endsWith('/cards')?[{id:'card-A',name:'Cartão A',currency:'BRL',balance:999}]:path.endsWith('/bills')?[]:path.includes('/open-bill')?{exportId:'snapshot-test',period:{dateFrom:'2026-10-31',dateTo:'2026-11-30',source:'CALENDAR_ESTIMATE'},excludedOutsidePeriodCount:2,bill:null,isOpenPreview:true,currency:'BRL',previewTotal:25,warnings:[],transactions:[],previewTransactions:[{id:'pending',item:'Compra em aberto',date:'2026-11-13',amount:25,currency:'BRL',status:'PENDING'}]}:null;
  if(!body)throw Error('Unexpected fixture request '+path);
  return {ok:true,json:async()=>body};
 });
 vi.stubGlobal('fetch',fetchMock);render(<App/>);
 await screen.findByText('Compra em aberto');
 expect(screen.getByText('Pendente')).toBeTruthy();
 expect(screen.getByText('Subtotal disponível')).toBeTruthy();
 fireEvent.change(screen.getByLabelText('Início da prévia'),{target:{value:'2026-10-29'}});
 fireEvent.change(screen.getByLabelText('Fim da prévia'),{target:{value:'2026-11-28'}});
 fireEvent.click(screen.getByText('Aplicar intervalo'));
 await waitFor(()=>expect(fetchMock.mock.calls.some(([url])=>String(url).endsWith('/open-bill?dateFrom=2026-10-29&dateTo=2026-11-28'))).toBe(true));
 await screen.findByText('Compra em aberto');
 expect(screen.queryByText('↓ Baixar Excel')).toBeNull();
 vi.spyOn(URL,'createObjectURL').mockReturnValue('blob:fixture');
 vi.spyOn(URL,'revokeObjectURL').mockImplementation(()=>{});
 const click=vi.spyOn(HTMLAnchorElement.prototype,'click').mockImplementation(()=>{});
 fireEvent.change(screen.getByLabelText('Início da prévia'),{target:{value:'2026-09-01'}});
 fireEvent.click(screen.getByText('↓ Baixar Excel da prévia'));
 await waitFor(()=>expect(click).toHaveBeenCalled());
 expect(fetchMock.mock.calls.some(([url])=>String(url).endsWith('/exports/snapshot-test'))).toBe(true);
 expect(fetchMock.mock.calls.some(([url])=>String(url)==='/api/v1/connections/a/cards/card-A/open-bill')).toBe(true);
});


test('bank selector belongs to section and switching banks keeps account statement open',async()=>{
 const fetchMock=vi.fn(async(input:RequestInfo|URL)=>{
  const path=String(input);const bank=path.includes('/connections/b/')?'B':'A';
  const body=path==='/api/v1/connections'?[{id:'a',name:'Banco A'},{id:'b',name:'Banco B'}]:path.endsWith('/cards')?[]:path.endsWith('/accounts')?[{id:`account-${bank}`,name:`Conta ${bank}`,currency:'BRL',balance:10}]:path.includes('/statement?')?{currency:'BRL',warnings:[],summary:{inflowCount:0,outflowCount:0,inflowTotal:0,outflowTotal:0,netFlow:0},inflows:[],outflows:[],pending:[],unclassified:[],dailySummary:[]}:[];
  return {ok:true,json:async()=>body};
 });
 vi.stubGlobal('fetch',fetchMock);render(<App/>);
 const selector=await screen.findByRole('combobox',{name:'Banco'});
 expect(selector.closest('aside')).toBeNull();expect(selector.closest('main')).not.toBeNull();
 fireEvent.click(screen.getByText('Extrato da conta'));
 await screen.findByText('Conta A');
 fireEvent.change(screen.getByRole('combobox',{name:'Banco'}),{target:{value:'b'}});
 await screen.findByText('Conta B');
 expect(screen.getByRole('heading',{name:'Cada movimento, no seu lugar.'})).toBeTruthy();
 expect(screen.getAllByRole('combobox',{name:'Banco'})).toHaveLength(1);
 expect(screen.queryByRole('combobox',{name:'Conta bancária'})).toBeNull();
 await waitFor(()=>expect(fetchMock.mock.calls.some(([url])=>String(url).includes('/connections/b/accounts/account-B/statement?'))).toBe(true));
});


test('menu collapses and statement direction filter changes visible movements',async()=>{
 const tx=(description:string,direction:string)=>({id:description,description,date:'2026-11-01',amount:10,currency:'BRL',status:'POSTED',direction});
 vi.stubGlobal('fetch',vi.fn(async(input:RequestInfo|URL)=>{
  const path=String(input);let body:unknown=[];
  if(path==='/api/v1/connections')body=[{id:'a',name:'Banco A'}];
  else if(path.endsWith('/accounts'))body=[{id:'account-a',name:'Conta A',currency:'BRL',balance:0}];
  else if(path.includes('/statement?'))body={currency:'BRL',warnings:[],summary:{inflowCount:1,outflowCount:1,inflowTotal:10,outflowTotal:10,netFlow:0},inflows:[tx('Entrada teste','CREDIT')],outflows:[tx('Saída teste','DEBIT')],pending:[],unclassified:[],dailySummary:[]};
  return {ok:true,json:async()=>body};
 }));
 render(<App/>);fireEvent.click(await screen.findByText('Extrato da conta'));
 await screen.findByText('Entrada teste');
 fireEvent.click(screen.getByRole('button',{name:'Recolher menu'}));
 expect(screen.queryByRole('button',{name:'Extrato da conta'})).toBeNull();
 fireEvent.click(screen.getByRole('button',{name:'Expandir menu'}));
 expect(screen.getByText('Extrato da conta')).toBeTruthy();
 fireEvent.change(screen.getByLabelText(/Tipo de transação/),{target:{value:'CREDIT'}});
 expect(screen.queryByText('Saída teste')).toBeNull();expect(screen.getByText('Entrada teste')).toBeTruthy();
 fireEvent.change(screen.getByLabelText(/Tipo de transação/),{target:{value:'DEBIT'}});
 expect(screen.queryByText('Entrada teste')).toBeNull();expect(screen.getByText('Saída teste')).toBeTruthy();
});

test('closed invoice downloads the displayed snapshot without querying the bank again',async()=>{
 const original=fixtures();
 const fetchMock=vi.fn(async(input:RequestInfo|URL)=>{
  const path=String(input);
  if(path==='/api/v1/exports/closed-snapshot')return {ok:true,blob:async()=>new Blob(['fixture'])};
  if(path.endsWith('/transactions'))return {ok:true,json:async()=>({...report('A'),exportId:'closed-snapshot'})};
  return original(input);
 });
 vi.stubGlobal('fetch',fetchMock);render(<App/>);
 await screen.findByText('Compra A');
 vi.spyOn(URL,'createObjectURL').mockReturnValue('blob:fixture');
 vi.spyOn(URL,'revokeObjectURL').mockImplementation(()=>{});
 const click=vi.spyOn(HTMLAnchorElement.prototype,'click').mockImplementation(()=>{});
 const before=fetchMock.mock.calls.length;
 fireEvent.click(screen.getByText('↓ Baixar Excel'));
 await waitFor(()=>expect(click).toHaveBeenCalled());
 expect(fetchMock.mock.calls.slice(before).map(([url])=>String(url))).toEqual(['/api/v1/exports/closed-snapshot']);
});
