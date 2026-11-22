import {afterEach,expect,test,vi} from 'vitest';
import {act,cleanup,fireEvent,render,screen,waitFor} from '@testing-library/react';
import {UnifiedCards} from './UnifiedCards';
import {App} from './main';
afterEach(()=>{cleanup();vi.unstubAllGlobals()});
const connections=[{id:'a',name:'Banco A'},{id:'b',name:'Banco B'}];
const card={id:'card-b',name:'Visa B',currency:'BRL',balance:100,connectionId:'b',connectionName:'Banco B'};
const result={status:'PARTIAL',cards:[card],connections:[{...connections[0],status:'FAILED',cardCount:null},{...connections[1],status:'SUCCESS',cardCount:1}],warnings:[]};

test('selects all or a subset and opens the card with its originating bank',async()=>{
 const fetchMock=vi.fn(async()=>({ok:true,json:async()=>result}));vi.stubGlobal('fetch',fetchMock);
 const open=vi.fn();render(<UnifiedCards connections={connections} onOpen={open}/>);
 expect(fetchMock).not.toHaveBeenCalled();
 fireEvent.click(screen.getByText('Consultar cartões'));
 await screen.findByRole('alert');
 expect(fetchMock.mock.calls[0]).toBeDefined();
 fireEvent.click(screen.getByRole('button',{name:'Ver faturas de Visa B — Banco B'}));
 expect(open).toHaveBeenCalledWith('b','card-b');
 fireEvent.click(screen.getByLabelText('Banco A'));
 expect(screen.queryByText('Visa B')).toBeNull();
 fireEvent.click(screen.getByText('Consultar cartões'));
 await waitFor(()=>expect(fetchMock).toHaveBeenLastCalledWith('/api/v1/cards/unified?connectionIds=b',expect.anything()));
 fireEvent.click(screen.getByText('Limpar seleção'));
 expect((screen.getByText('Consultar cartões') as HTMLButtonElement).disabled).toBe(true);
});

test('opening a unified card loads bills and transactions only in its bank',async()=>{
 const fetchMock=vi.fn(async(input:RequestInfo|URL)=>{
  const path=String(input);
  let body:unknown=[];
  if(path==='/api/v1/connections')body=connections;
  else if(path.includes('/cards/unified?'))body={...result,status:'COMPLETE'};
  else if(path==='/api/v1/connections/b/cards')body=[{...card,id:'another-card'},{...card}];
  else if(path==='/api/v1/connections/b/cards/card-b/bills')body=[{id:'bill-b',dueDate:'2026-11-10',totalAmount:100,currency:'BRL'}];
  else if(path==='/api/v1/connections/b/bills/bill-b/transactions')body={bill:{id:'bill-b',totalAmount:100,currency:'BRL'},exportTotal:100,exportDifference:0,warnings:[],transactions:[],exportTransactions:[{id:'tx',item:'Compra B',description:'',date:'2026-11-01',amount:100,currency:'BRL',status:'POSTED'}]};
  return {ok:true,json:async()=>body};
 });
 vi.stubGlobal('fetch',fetchMock);render(<App/>);
 fireEvent.click(await screen.findByText('Todos os cartões'));
 fireEvent.click(screen.getByText('Consultar cartões'));
 fireEvent.click(await screen.findByRole('button',{name:'Ver faturas de Visa B — Banco B'}));
 await screen.findByText('Compra B');
 expect(fetchMock.mock.calls.some(([url])=>String(url).includes('/a/cards/card-b'))).toBe(false);
 expect(fetchMock.mock.calls.some(([url])=>String(url).includes('/another-card/bills'))).toBe(false);
});


test('changing selection ignores a late response even when fetch does not abort',async()=>{
 let resolve!:(value:unknown)=>void;
 const pending=new Promise(done=>{resolve=done});
 vi.stubGlobal('fetch',vi.fn(async()=>({ok:true,json:()=>pending})));
 render(<UnifiedCards connections={connections} onOpen={vi.fn()}/>);
 fireEvent.click(screen.getByText('Consultar cartões'));
 fireEvent.click(screen.getByLabelText('Banco A'));
 await act(async()=>{resolve(result);await pending});
 expect(screen.queryByText('Visa B')).toBeNull();
 expect(screen.queryByRole('alert')).toBeNull();
 expect((screen.getByText('Consultar cartões') as HTMLButtonElement).disabled).toBe(false);
});
