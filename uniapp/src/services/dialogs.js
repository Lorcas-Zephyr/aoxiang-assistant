import { reactive } from 'vue'

export const dialogState=reactive({current:null,value:'',resolve:null})
function open(current,callback){
  if(typeof uni==='undefined')return
  dialogState.current=current
  dialogState.value=current.value||''
  dialogState.resolve=callback||null
}
export function showGlassModal(options={}){
  const {success,...config}=options
  open({kind:'modal',showCancel:true,confirmText:'确定',cancelText:'取消',...config},success)
}
export function showGlassActionSheet(options={}){
  const {success,...config}=options
  open({kind:'actions',...config},success)
}
export function finishGlassDialog(confirm=true,tapIndex=-1){
  const current=dialogState.current,callback=dialogState.resolve
  if(!current)return
  const result=current.kind==='actions'?{tapIndex}:{confirm,content:dialogState.value}
  dialogState.current=null;dialogState.resolve=null
  callback?.(result)
}
