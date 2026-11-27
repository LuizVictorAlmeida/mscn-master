(function () {
  'use strict';

  function textoSeguro(valor, fallback) {
    if (valor === null || valor === undefined) return fallback;
    const limpo = String(valor).trim();
    return limpo.length > 0 ? limpo : fallback;
  }

  function obterElementos() {
    return {
      modal: document.getElementById('modalEtiqueta2D'),
      canvas: document.getElementById('dmCanvas'),
      fallback: document.getElementById('dmFallbackMsg'),
      uid: document.getElementById('etqUid'),
      pn: document.getElementById('etqPn'),
      lote: document.getElementById('etqLote'),
      qtd: document.getElementById('etqQtd'),
      fabricante: document.getElementById('etqFabricante'),
      endereco: document.getElementById('etqEndereco'),
      condicao: document.getElementById('etqCondicao')
    };
  }

  function renderizarDataMatrix(canvas, fallbackEl, uid) {
    if (!canvas) return;
    const ctx = canvas.getContext('2d');
    if (ctx) {
      ctx.clearRect(0, 0, canvas.width, canvas.height);
    }

    if (typeof window.bwipjs !== 'undefined' && typeof window.bwipjs.toCanvas === 'function') {
      try {
        window.bwipjs.toCanvas(canvas, {
          bcid: 'datamatrix',
          text: uid,
          scale: 4,
          paddingwidth: 2,
          paddingheight: 2,
          backgroundcolor: 'FFFFFF'
        });
        if (fallbackEl) fallbackEl.hidden = true;
        return;
      } catch (err) {
        if (fallbackEl) {
          fallbackEl.textContent = 'Erro ao gerar DataMatrix: ' + uid;
          fallbackEl.hidden = false;
        }
        return;
      }
    }

    if (fallbackEl) {
      fallbackEl.textContent = 'UID: ' + uid + ' (biblioteca 2D offline)';
      fallbackEl.hidden = false;
    }
  }

  function abrirModal(dados) {
    const el = obterElementos();
    if (!el.modal) return;

    const uid = textoSeguro(dados.uid, 'MSCN-000000').toUpperCase();
    const pn = textoSeguro(dados.pn, '—');
    const lote = textoSeguro(dados.lote, '—');
    const qtd = textoSeguro(dados.qtd, '0');
    const fabricante = textoSeguro(dados.fabricante, '—');
    const endereco = textoSeguro(dados.endereco, '—');
    const condicao = textoSeguro(dados.condicao, 'LACRADO').toUpperCase();

    el.uid.textContent = uid;
    el.pn.textContent = pn;
    el.lote.textContent = lote;
    el.qtd.textContent = qtd + ' un.';
    el.fabricante.textContent = fabricante;
    el.endereco.textContent = endereco;
    el.condicao.textContent = condicao;
    el.condicao.className = 'etq-condicao-tag ' + (condicao === 'FRACIONADO' ? 'tag-fracionado' : 'tag-lacrado');

    renderizarDataMatrix(el.canvas, el.fallback, uid);

    el.modal.hidden = false;
    document.body.classList.add('modal-aberto');
  }

  function fecharModal() {
    const el = obterElementos();
    if (!el.modal) return;
    el.modal.hidden = true;
    document.body.classList.remove('modal-aberto');
  }

  window.MscnEtiqueta2D = {
    abrir: abrirModal,
    fechar: fecharModal
  };

  document.addEventListener('DOMContentLoaded', function () {
    const el = obterElementos();
    if (!el.modal) return;

    document.addEventListener('click', function (event) {
      const btn = event.target.closest('.btn-abrir-etiqueta');
      if (!btn) return;
      abrirModal({
        uid: btn.dataset.uid,
        pn: btn.dataset.pn,
        lote: btn.dataset.lote,
        qtd: btn.dataset.qtd,
        fabricante: btn.dataset.fabricante,
        endereco: btn.dataset.endereco,
        condicao: btn.dataset.condicao
      });
    });

    const btnFecharTopo = document.getElementById('btnFecharEtiquetaTopo');
    const btnFecharRodape = document.getElementById('btnFecharEtiquetaRodape');
    const btnImprimir = document.getElementById('btnImprimirEtiqueta');

    if (btnFecharTopo) btnFecharTopo.addEventListener('click', fecharModal);
    if (btnFecharRodape) btnFecharRodape.addEventListener('click', fecharModal);
    if (btnImprimir) {
      btnImprimir.addEventListener('click', function () {
        window.print();
      });
    }

    el.modal.addEventListener('click', function (event) {
      if (event.target === el.modal) {
        fecharModal();
      }
    });

    document.addEventListener('keydown', function (event) {
      if (event.key === 'Escape' && !el.modal.hidden) {
        fecharModal();
      }
    });

    const autoTrigger = document.getElementById('autoAbrirEtiquetaData');
    if (autoTrigger) {
      abrirModal({
        uid: autoTrigger.dataset.uid,
        pn: autoTrigger.dataset.pn,
        lote: autoTrigger.dataset.lote,
        qtd: autoTrigger.dataset.qtd,
        fabricante: autoTrigger.dataset.fabricante,
        endereco: autoTrigger.dataset.endereco,
        condicao: autoTrigger.dataset.condicao
      });
    }
  });
})();
