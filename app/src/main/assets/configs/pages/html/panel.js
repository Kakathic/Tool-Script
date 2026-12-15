const $ = (id) => document.getElementById(id);

$('btnModel').onclick = async () => {
  const r = await ToolScript.exec('getprop ro.product.model', { timeout: 10 });
  $('outModel').textContent = r.ok ? r.output.trim() : 'Lỗi (mã ' + r.code + '): ' + r.output;
};

let streamId = null;
$('btnStream').onclick = () => {
  $('outStream').textContent = '';
  streamId = ToolScript.execStream(
    'for i in 1 2 3 4 5; do echo "dòng $i"; sleep 1; done',
    (chunk) => { $('outStream').textContent += chunk; },
    (r) => { $('outStream').textContent += r.canceled ? '[đã dừng]' : '[xong, mã ' + r.code + ']'; streamId = null; }
  );
};
$('btnCancel').onclick = () => { if (streamId) ToolScript.cancel(streamId); };

$('btnRunLive').onclick = async () => {
  const r = await ToolScript.run('for i in 1 2 3; do echo "bước $i"; sleep 1; done', { shell: 'live', title: 'Chạy thử' });
  $('outRun').textContent = 'Xong, mã ' + r.code;
};

$('btnPane').onclick = () => { $('pane').hidden = false; };
ToolScript.onBack(() => {
  if ($('pane').hidden) return false;
  $('pane').hidden = true;
  return true;
});

$('outVars').textContent = 'ROOT_MODE = ' + ToolScript.get('ROOT_MODE');
