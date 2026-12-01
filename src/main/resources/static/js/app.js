(function(){
  var pal={navy:'#173F34',navy2:'#8DB87A',em:'#3F7F57',em2:'#2F6B47',grid:'#EADFCB',mut:'#6E6A5C',amber:'#E3BE8F',blue:'#B88A5A',violet:'#7A4B35'};
  window.ISSAS={pal:pal,
    chart:function(id,type,data,opts){
      var el=document.getElementById(id); if(!el||!window.Chart) return null;
      Chart.defaults.font.family='"Plus Jakarta Sans",sans-serif'; Chart.defaults.color=pal.mut;
      var o=Object.assign({responsive:true,maintainAspectRatio:false,plugins:{legend:{display:(data.datasets||[]).length>1,position:'bottom',labels:{usePointStyle:true,boxWidth:8}}}},opts||{});
      if(type==='bar'||type==='line'){o.scales=Object.assign({y:{beginAtZero:true,max:100,grid:{color:pal.grid}},x:{grid:{display:false}}},o.scales||{});}
      return new Chart(el,{type:type,data:data,options:o});
    },
    gauge:function(id,value){
      var c=value>=65?pal.em:value>=50?pal.amber:'#B3412F';
      return ISSAS.chart(id,'doughnut',{labels:['Score','Gap'],datasets:[{data:[value,100-value],backgroundColor:[c,'#EADFCB'],borderWidth:0,borderRadius:6}]},{cutout:'78%',rotation:-120,circumference:240,plugins:{legend:{display:false},tooltip:{enabled:false}}});
    }
  };
  document.addEventListener('DOMContentLoaded',function(){
    var nav=document.getElementById('mainnav'),tg=document.querySelector('[data-nav-toggle]');
    if(tg) tg.addEventListener('click',function(){nav.classList.toggle('open');});
    document.querySelectorAll('.dd-btn').forEach(function(b){b.addEventListener('click',function(e){
      e.stopPropagation();var d=b.parentElement,was=d.classList.contains('open');
      document.querySelectorAll('.dd.open').forEach(function(x){x.classList.remove('open');}); if(!was) d.classList.add('open');});});
    document.addEventListener('click',function(){document.querySelectorAll('.dd.open').forEach(function(x){x.classList.remove('open');});});
    // dialogs
    document.querySelectorAll('[data-open]').forEach(function(b){b.addEventListener('click',function(){
      var d=document.getElementById(b.dataset.open); if(!d) return; var f=d.querySelector('form');
      var t=d.querySelector('.dlg-title');
      if(t&&!d.dataset.defaultTitle) d.dataset.defaultTitle=t.textContent;
      if(f){f.reset();
        f.querySelectorAll('input[type=hidden]').forEach(function(i){ i.value=''; }); /* reset() keeps hidden values set from a previous edit */
        Object.keys(b.dataset).forEach(function(k){ if(k==='open'||k==='title'||k==='checks') return;
          var el=f.elements[k]; if(el) el.value=b.dataset[k]; });
        if(b.dataset.checks!==undefined){ var ids=b.dataset.checks.split(',');
          f.querySelectorAll('input[type=checkbox]').forEach(function(c){ c.checked=ids.indexOf(c.value)>-1; }); }
        if(b.dataset.action) f.action=b.dataset.action; }
      if(t) t.textContent=b.dataset.title||d.dataset.defaultTitle;
      d.showModal();});});
    document.querySelectorAll('dialog').forEach(function(d){
      d.addEventListener('click',function(e){ if(e.target===d) d.close(); });
      d.querySelectorAll('[data-close]').forEach(function(x){x.addEventListener('click',function(){d.close();});});});
    document.querySelectorAll('form[data-confirm]').forEach(function(f){f.addEventListener('submit',function(e){ if(!confirm(f.dataset.confirm)) e.preventDefault();});});
    // tabs
    document.querySelectorAll('[data-tabs]').forEach(function(box){
      var btns=box.querySelectorAll('[data-tab]'),root=document.getElementById(box.dataset.tabs);
      btns.forEach(function(b){b.addEventListener('click',function(){
        btns.forEach(function(x){x.classList.toggle('on',x===b);});
        root.querySelectorAll('.panel').forEach(function(p){p.classList.toggle('on',p.dataset.panel===b.dataset.tab);});});});
    });
    // live filter
    document.querySelectorAll('[data-live]').forEach(function(inp){inp.addEventListener('input',function(){
      var q=inp.value.toLowerCase();document.querySelectorAll(inp.dataset.live+' tbody tr').forEach(function(tr){tr.style.display=tr.textContent.toLowerCase().indexOf(q)>-1?'':'none';});});});
    document.querySelectorAll('[data-autosubmit]').forEach(function(s){s.addEventListener('change',function(){s.form.submit();});});
    // demo credentials
    document.querySelectorAll('[data-cred]').forEach(function(b){b.addEventListener('click',function(){
      document.getElementById('email').value=b.dataset.cred;document.getElementById('password').value='Issas@2026';});});
    // language switch: keeps the current page and its filters
    document.querySelectorAll('[data-lang]').forEach(function(a){a.addEventListener('click',function(e){
      e.preventDefault();var u=new URL(window.location.href);u.searchParams.set('lang',a.dataset.lang);window.location.href=u.toString();});});
    // password show
    var fl=document.querySelector('.flash'); if(fl) setTimeout(function(){fl.style.display='none';},6000);
  });
})();
