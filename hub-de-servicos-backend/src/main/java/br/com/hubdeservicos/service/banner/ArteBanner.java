package br.com.hubdeservicos.service.banner;

import br.com.hubdeservicos.service.banner.ConteudoBanner.Dados;
import java.text.Normalizer;
import java.util.Locale;
import org.springframework.stereotype.Component;
import org.springframework.web.util.HtmlUtils;

@Component
public class ArteBanner {
    public record Arte(String html, String css) {}

    private static final String CSS = """
            *{box-sizing:border-box}body{margin:0}
            article{position:relative;width:352px;height:188px;background:#20392e;color:#fffcf6;
              font-family:Arial,sans-serif;overflow:hidden}
            .fundo{position:absolute;right:0;top:0;color:#9bb099;width:130px;height:131px}
            header{position:absolute;top:14px;left:17px;color:#ffb586;font:bold 11px Arial,sans-serif;
              letter-spacing:1.6px;text-transform:uppercase;display:flex;align-items:center;gap:8px}
            header:before{content:'';width:18px;height:3px;background:#ee9664;border-radius:4px}
            main{position:absolute;top:34px;bottom:64px;left:16px;right:14px;display:flex;
              flex-direction:column;justify-content:center;gap:4px;font-size:18px;font-weight:700}
            main div,footer div{display:flex;align-items:center;gap:9px}
            main svg,footer svg{flex:none;width:22px;height:22px;color:#ffbc91}
            main span{overflow-wrap:anywhere;line-height:1.16}
            .unica{font:bold 26px Georgia,serif}
            .longa{font-size:17px}
            footer{position:absolute;bottom:0;width:100%;height:57px;background:#fae6d6;color:#21392e;
              display:flex;align-items:center;justify-content:space-between;padding:0 16px;font-size:14px;font-weight:bold}
            footer svg{color:#914626}footer span{display:grid;gap:3px}
            small{font:normal 13px Arial,sans-serif}
            b{font-size:12px;border-radius:15px;padding:6px 9px;background:#ffe0ca;color:#70331f}
            header b{letter-spacing:0;text-transform:none;padding:3px 8px}
            """;
    private static final String FUNDO = """
            <svg class="fundo" viewBox="0 0 130 131" fill="none" stroke="currentColor" aria-hidden="true">
              <circle cx="103" cy="61" r="86" fill="#294737" stroke="none"/>
              <circle cx="103" cy="61" r="76" opacity=".18"/>
              <g opacity=".27" stroke-width="2" stroke-linecap="round" transform="rotate(-12 86 69)">
                <path d="M39 84h99M44 84a44 39 0 0 1 88 0M51 89q6 10 19 10h38q10 0 18-10M83 44a5 5 0 1 1 10 0"/>
                <path d="M54 74q3-12 14-17M70 35c-8-7 6-9-1-18M105 37c-9-9 7-12 0-21M86 25c-7-6 5-9 0-15"/>
              </g>
            </svg>
            """;

    public Arte montar(String empresa, Dados dados) {
        var vagas = dados.vagas();
        var jornadas = dados.jornadas();
        // Até três rótulos curtos ou um longo com quebra livre, mesmo para letras largas.
        int curtas = (int) vagas.stream().limit(3).takeWhile(nome -> nome.length() <= 15).count();
        int mostrar = vagas.isEmpty() ? 0 : Math.max(1, curtas);
        String titulo = vagas.isEmpty() ? "Oportunidade" : "Estamos contratando";
        int demais = vagas.size() - mostrar;
        if (demais > 0) titulo += " <b>+" + demais + (demais == 1 ? " vaga" : " vagas") + "</b>";
        StringBuilder linhas = new StringBuilder();
        for (int i = 0; i < Math.max(1, mostrar); i++) {
            String nome = vagas.isEmpty() ? "Vaga de trabalho" : vagas.get(i);
            String estilo = mostrar > 1 ? "" : nome.length() > 16 ? "longa" : "unica";
            linhas.append("<div class=\"").append(estilo).append("\">").append(icone(funcao(nome)))
                    .append("<span>").append(HtmlUtils.htmlEscape(nome)).append("</span></div>");
        }
        if (vagas.isEmpty() && empresa != null && !empresa.isBlank() && empresa.length() <= 25) {
            linhas.append("<div><span>").append(HtmlUtils.htmlEscape(empresa)).append("</span></div>");
        }
        String rodape = "";
        if (!jornadas.isEmpty()) {
            var primeira = jornadas.getFirst();
            rodape = "<div>" + icone("M4 5h16v16H4zM4 10h16M8 3v4m8-4v4M8 14h2m4 0h2M8 17h2")
                    + "<span>" + primeira.datas() + "<small>" + primeira.horario() + "</small></span></div>";
            if (jornadas.size() > 1) rodape += "<b>+" + (jornadas.size() - 1) + " jornada"
                    + (jornadas.size() == 2 ? "" : "s") + "</b>";
        }
        String html = "<article>" + FUNDO + "<header>" + titulo + "</header><main>" + linhas
                + "</main><footer>" + rodape + "</footer></article>";
        var arte = new Arte(html, CSS);
        return arte;
    }

    private static String icone(String caminho) {
        return "<svg viewBox='0 0 24 24' fill='none' stroke='currentColor' stroke-width='1.8' "
                + "stroke-linecap='round' stroke-linejoin='round'><path d='" + caminho + "'/></svg>";
    }

    private static String funcao(String nome) {
        String chave = Normalizer.normalize(nome.toLowerCase(Locale.ROOT), Normalizer.Form.NFD)
                .replaceAll("\\p{M}+", "");
        if (chave.contains("pizza")) return "M3 5Q12 0 21 5L12 22ZM5 9Q12 5 19 9M10 11h1m3 2h1";
        if (chave.contains("barman") || chave.contains("bartender") || chave.contains("drink")) return "M2 4h20L12 14ZM12 14v7M7 21h10M6 8h12";
        if (chave.contains("salad")) return "M2 12h20a10 9 0 0 1-20 0M12 12Q2 12 4 3q9 0 8 9Q11 4 19 4q0 8-7 8";
        if (chave.contains("confeit") || chave.contains("doce")) return "M4 10h16v11H4zM4 14q4 4 8 0q4 4 8 0M8 10V5m8 5V5M8 2v1m8-1v1";
        if (chave.contains("garc") || chave.contains("copeir")) return "M2 17h20M4 17a8 8 0 0 1 16 0M12 9V6m-2 0h4M6 20h12";
        if (chave.contains("cozinh") || chave.contains("chef")) return "M5 15a5 5 0 0 1 2-10a6 6 0 0 1 10 0a5 5 0 0 1 2 10v6H5zM5 17h14M10 12v5m4-5v5";
        return "M3 7h18v14H3zM8 7V3h8v4M3 12q9 4 18 0M12 13v3";
    }
}
