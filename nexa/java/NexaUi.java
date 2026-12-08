package com.termux.app;

import android.app.Activity;
import android.app.AlertDialog;
import android.graphics.Color;
import android.graphics.Rect;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Environment;
import android.os.Handler;
import android.os.Looper;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowInsets;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.File;
import java.io.InputStreamReader;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Calendar;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * NEXA Terminal (nexa-terminal-2): a cara nova do Termux, feita em cima da tela original sem mexer no terminal.
 * Abas embaixo (Terminal, Zips, Builds, Projetos), painel do Nexi em cima do terminal e um Nexi flutuante
 * com os comandos. Tudo que é ação só ESCREVE o comando no terminal (o terminal continua sendo o Termux).
 */
public final class NexaUi {
    private static final int BG = Color.parseColor("#0B0C0A");
    private static final int CARD = Color.parseColor("#151713");
    private static final int CARD2 = Color.parseColor("#1D201A");
    private static final int LIME = Color.parseColor("#C6F432");
    private static final int FG = Color.parseColor("#E8EBE4");
    private static final int DIM = Color.parseColor("#868C80");
    private static final int AMBAR = Color.parseColor("#F5B942");
    private static final int ERRO = Color.parseColor("#FF8A80");
    private static final String HOME = "/data/data/com.termux/files/home";
    private static final String PREFIX = "/data/data/com.termux/files/usr";
    private static final String[] REPOS = {"eualexsantos1353-code/nexa-app", "eualexsantos1353-code/nexa-terminal"};

    private final Activity act;
    private final Handler ui = new Handler(Looper.getMainLooper());
    private View original;
    private LinearLayout paginaTerm;
    private FrameLayout[] paginas = new FrameLayout[4];
    private TextView[] abas = new TextView[4];
    private LinearLayout nav;
    private LinearLayout painel;
    private LinearLayout painelCorpo;
    private TextView painelResumo;
    private TextView[] stats = new TextView[3];
    private ImageView fab;
    private int atual = 0;
    private boolean painelAberto = true;

    private NexaUi(Activity a) {
        act = a;
    }

    public static void attach(Activity a) {
        try {
            if (new File(HOME + "/.nexa/sem-layout").exists()) return;
            final android.content.SharedPreferences sp = a.getSharedPreferences("nexa_ui", 0);
            int quedas = sp.getInt("quedas", 0);
            if (sp.getBoolean("montando", false)) quedas++;
            if (quedas >= 2) {
                sp.edit().putBoolean("montando", false).putInt("quedas", quedas).commit();
                return; // caiu 2 vezes: fica com a tela normal do Termux
            }
            sp.edit().putBoolean("montando", true).putInt("quedas", quedas).commit();
            new NexaUi(a).montar();
            new Handler(Looper.getMainLooper()).postDelayed(
                () -> sp.edit().putBoolean("montando", false).putInt("quedas", 0).commit(), 8000);
        } catch (Throwable t) {
            // se algo der errado, o Termux continua como era
        }
    }

    private int dp(float v) {
        return (int) TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v, act.getResources().getDisplayMetrics());
    }

    private GradientDrawable fundo(int cor, float raio, int borda) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(cor);
        g.setCornerRadius(dp(raio));
        if (borda != 0) g.setStroke(dp(1), borda);
        return g;
    }

    private TextView texto(String s, float sp, int cor, boolean negrito, boolean mono) {
        TextView t = new TextView(act);
        t.setText(s);
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp);
        t.setTextColor(cor);
        t.setTypeface(mono ? Typeface.MONOSPACE : Typeface.DEFAULT, negrito ? Typeface.BOLD : Typeface.NORMAL);
        return t;
    }

    private TextView botao(String s, boolean destaque, View.OnClickListener acao) {
        TextView b = texto(s, 13, destaque ? BG : FG, true, false);
        b.setGravity(Gravity.CENTER);
        b.setPadding(dp(14), 0, dp(14), 0);
        b.setMinHeight(dp(40));
        b.setBackground(fundo(destaque ? LIME : CARD2, 20, 0));
        b.setOnClickListener(acao);
        return b;
    }

    // ---------- montagem ----------
    private void montar() {
        ViewGroup content = act.findViewById(android.R.id.content);
        if (content == null || content.getChildCount() == 0 || content.getTag() != null) return;
        if (content.findViewWithTag("nexa-raiz") != null) return;
        content.setTag("nexa");
        original = content.getChildAt(0);
        content.removeView(original);

        LinearLayout raiz = new LinearLayout(act);
        raiz.setOrientation(LinearLayout.VERTICAL);
        raiz.setBackgroundColor(BG);
        raiz.setTag("nexa-raiz");

        FrameLayout palco = new FrameLayout(act);
        raiz.addView(palco, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        // aba Terminal = painel do Nexi + o Termux original
        paginaTerm = new LinearLayout(act);
        paginaTerm.setOrientation(LinearLayout.VERTICAL);
        paginaTerm.addView(criarPainel());
        FrameLayout casca = new FrameLayout(act);
        casca.addView(original, new FrameLayout.LayoutParams(-1, -1));
        paginaTerm.addView(casca, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        FrameLayout p0 = new FrameLayout(act);
        p0.addView(paginaTerm, new FrameLayout.LayoutParams(-1, -1));
        // nexa-terminal-7: sem Nexi flutuante — os comandos abrem tocando no Nexi do painel de cima
        paginas[0] = p0;
        for (int i = 1; i < 4; i++) {
            paginas[i] = new FrameLayout(act);
            paginas[i].setBackgroundColor(BG);
            paginas[i].setVisibility(View.GONE);
        }
        for (FrameLayout p : paginas) palco.addView(p, new FrameLayout.LayoutParams(-1, -1));

        raiz.addView(criarNav());
        content.addView(raiz, new FrameLayout.LayoutParams(-1, -1));

        atualizarPainel();
        vigiarTeclado(raiz);
        // nexa-terminal-4: respeita a barra de cima (relógio) e a de gestos; tira o espaço vazio sobre o terminal
        raiz.setOnApplyWindowInsetsListener((v, ins) -> {
            try {
                int t = ins.getSystemWindowInsetTop(), b = ins.getSystemWindowInsetBottom();
                int alto = v.getRootView().getHeight();
                boolean teclado = b > (alto > 0 ? alto * 0.2 : dp(200));
                v.setPadding(0, t, 0, 0);
                nav.setPadding(dp(4), dp(6), dp(4), dp(8) + (teclado ? 0 : b));
                WindowInsets r = ins.replaceSystemWindowInsets(ins.getSystemWindowInsetLeft(), 0,
                    ins.getSystemWindowInsetRight(), teclado ? b : 0);
                ViewGroup g = (ViewGroup) v;
                for (int i = 0; i < g.getChildCount(); i++) g.getChildAt(i).dispatchApplyWindowInsets(r);
                return ins.consumeSystemWindowInsets();
            } catch (Throwable e) {
                return ins;
            }
        });
        raiz.requestApplyInsets();
    }

    private View criarPainel() {
        painel = new LinearLayout(act);
        painel.setOrientation(LinearLayout.VERTICAL);
        painel.setPadding(dp(14), dp(12), dp(14), dp(12));
        painel.setBackground(fundo(CARD, 22, Color.parseColor("#2A2E26")));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.setMargins(dp(10), dp(10), dp(10), dp(4));
        painel.setLayoutParams(lp);

        LinearLayout topo = new LinearLayout(act);
        topo.setGravity(Gravity.CENTER_VERTICAL);
        ImageView nexi = new ImageView(act);
        nexi.setImageResource(com.termux.R.mipmap.nexa_launcher);
        topo.addView(nexi, new LinearLayout.LayoutParams(dp(42), dp(42)));
        nexi.setContentDescription("Comandos do Nexi");
        nexi.setOnClickListener(v -> menuComandos());
        LinearLayout tx = new LinearLayout(act);
        tx.setOrientation(LinearLayout.VERTICAL);
        tx.setPadding(dp(10), 0, 0, 0);
        tx.addView(texto(saudacao() + ", Alexsandro", 16, FG, true, false));
        painelResumo = texto("", 13, DIM, false, false);
        tx.addView(painelResumo);
        topo.addView(tx, new LinearLayout.LayoutParams(0, -2, 1f));
        tx.setOnClickListener(v -> menuComandos());
        painelAberto = act.getSharedPreferences("nexa_ui", 0).getBoolean("painel_aberto", false); // nexa-terminal-8: limpo por padrão
        TextView seta = texto(painelAberto ? "▴" : "▾", 16, FG, true, false);
        seta.setGravity(Gravity.CENTER);
        seta.setBackground(fundo(CARD2, 18, 0));
        seta.setOnClickListener(v -> {
            painelAberto = !painelAberto;
            act.getSharedPreferences("nexa_ui", 0).edit().putBoolean("painel_aberto", painelAberto).apply();
            painelCorpo.setVisibility(painelAberto ? View.VISIBLE : View.GONE);
            seta.setText(painelAberto ? "▴" : "▾");
        });
        topo.addView(seta, new LinearLayout.LayoutParams(dp(36), dp(36)));
        painel.addView(topo);

        painelCorpo = new LinearLayout(act);
        painelCorpo.setOrientation(LinearLayout.VERTICAL);
        LinearLayout grade = new LinearLayout(act);
        grade.setPadding(0, dp(10), 0, 0);
        String[] rot = {"APP", "JARVIS", "ZIPS"};
        for (int i = 0; i < 3; i++) {
            LinearLayout c = new LinearLayout(act);
            c.setOrientation(LinearLayout.VERTICAL);
            c.setPadding(dp(10), dp(8), dp(10), dp(8));
            c.setBackground(fundo(CARD2, 14, 0));
            c.addView(texto(rot[i], 11, DIM, true, false));
            stats[i] = texto("—", 15, LIME, true, true);
            c.addView(stats[i]);
            LinearLayout.LayoutParams cl = new LinearLayout.LayoutParams(0, -2, 1f);
            if (i < 2) cl.setMarginEnd(dp(8));
            grade.addView(c, cl);
        }
        painelCorpo.addView(grade);
        TextView ap = botao("Aplicar o zip mais novo", true, v -> comando("aplicar"));
        LinearLayout.LayoutParams al = new LinearLayout.LayoutParams(-1, dp(44));
        al.topMargin = dp(10);
        painelCorpo.addView(ap, al);
        painel.addView(painelCorpo);
        painelCorpo.setVisibility(painelAberto ? View.VISIBLE : View.GONE);
        painel.setOnClickListener(v -> {
            if (fabEscondido) mostrarFab();
            atualizarPainel();
        });
        return painel;
    }

    private View criarFab() {
        fab = new ImageView(act);
        fab.setTag("nexa-fab");
        fab.setImageResource(com.termux.R.mipmap.nexa_launcher);
        fab.setPadding(dp(6), dp(6), dp(6), dp(6));
        fab.setBackground(fundo(CARD, 32, LIME));
        fab.setContentDescription("Comandos do Nexi");
        FrameLayout.LayoutParams fl = new FrameLayout.LayoutParams(dp(60), dp(60), Gravity.BOTTOM | Gravity.END);
        fl.setMargins(0, 0, dp(14), dp(110));
        fab.setLayoutParams(fl);
        fab.setOnClickListener(v -> menuComandos());
        // nexa-terminal-6: o Nexi flutuante não atrapalha o print — fica quase invisível parado,
        // dá para arrastar para um canto (a posição fica guardada) e segurar esconde até tocar no painel de cima.
        final android.content.SharedPreferences sp = act.getSharedPreferences("nexa_ui", 0);
        fab.setTranslationX(sp.getFloat("fab_x", 0));
        fab.setTranslationY(sp.getFloat("fab_y", 0));
        final float[] ini = new float[4];
        final boolean[] arrastou = {false};
        fab.setOnTouchListener((v, e) -> {
            switch (e.getActionMasked()) {
                case MotionEvent.ACTION_DOWN:
                    ini[0] = e.getRawX(); ini[1] = e.getRawY(); ini[2] = v.getTranslationX(); ini[3] = v.getTranslationY();
                    arrastou[0] = false;
                    acordarFab();
                    return false;
                case MotionEvent.ACTION_MOVE:
                    float dx = e.getRawX() - ini[0], dy = e.getRawY() - ini[1];
                    if (!arrastou[0] && Math.hypot(dx, dy) > dp(10)) arrastou[0] = true;
                    if (arrastou[0]) {
                        v.setTranslationX(ini[2] + dx);
                        v.setTranslationY(ini[3] + dy);
                        v.cancelLongPress();
                        return true;
                    }
                    return false;
                case MotionEvent.ACTION_UP:
                case MotionEvent.ACTION_CANCEL:
                    if (arrastou[0]) {
                        sp.edit().putFloat("fab_x", v.getTranslationX()).putFloat("fab_y", v.getTranslationY()).apply();
                        v.setPressed(false);
                        acordarFab();
                        return true;
                    }
                    acordarFab();
                    return false;
            }
            return false;
        });
        fab.setOnLongClickListener(v -> {
            fabEscondido = true;
            fab.setVisibility(View.GONE);
            android.widget.Toast.makeText(act, "Nexi escondido. Toque no painel de cima para ele voltar.", android.widget.Toast.LENGTH_LONG).show();
            return true;
        });
        acordarFab();
        return fab;
    }

    private boolean fabEscondido = false;
    private final Runnable apagarFab = () -> {
        try {
            if (fab != null) fab.animate().alpha(0.18f).scaleX(0.82f).scaleY(0.82f).setDuration(400).start();
        } catch (Throwable ignored) {
        }
    };

    private void acordarFab() {
        if (fab == null) return;
        ui.removeCallbacks(apagarFab);
        fab.animate().cancel();
        fab.setAlpha(1f);
        fab.setScaleX(1f);
        fab.setScaleY(1f);
        ui.postDelayed(apagarFab, 3500);
    }

    private void mostrarFab() {
        if (fab == null) return;
        fabEscondido = false;
        fab.setVisibility(View.VISIBLE);
        acordarFab();
    }

    private View criarNav() {
        nav = new LinearLayout(act);
        nav.setBackgroundColor(BG);
        nav.setPadding(dp(4), dp(6), dp(4), dp(8));
        String[][] it = {{">_", "Terminal"}, {"⇣", "Zips"}, {"⟳", "Builds"}, {"▤", "Projetos"}};
        for (int i = 0; i < 4; i++) {
            final int k = i;
            TextView t = texto(it[i][0] + "\n" + it[i][1], 12, DIM, true, false);
            t.setGravity(Gravity.CENTER);
            t.setLineSpacing(dp(2), 1f);
            t.setOnClickListener(v -> irPara(k));
            abas[i] = t;
            nav.addView(t, new LinearLayout.LayoutParams(0, dp(54), 1f));
        }
        marcarAba();
        return nav;
    }

    private void marcarAba() {
        for (int i = 0; i < 4; i++) {
            abas[i].setTextColor(i == atual ? LIME : DIM);
            abas[i].setBackground(i == atual ? fundo(CARD, 16, 0) : null);
        }
    }

    private void irPara(int k) {
        atual = k;
        for (int i = 0; i < 4; i++) paginas[i].setVisibility(i == k ? View.VISIBLE : View.GONE);
        marcarAba();
        if (k == 0) {
            atualizarPainel();
            View tv = acharTerminal(original);
            if (tv != null) tv.requestFocus();
        } else if (k == 1) mostrarZips();
        else if (k == 2) mostrarBuilds();
        else mostrarProjetos();
    }

    // ---------- terminal ----------
    private View acharTerminal(View v) {
        if (v == null) return null;
        if (v instanceof com.termux.view.TerminalView) return v;
        if (v instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) {
                View r = acharTerminal(g.getChildAt(i));
                if (r != null) return r;
            }
        }
        return null;
    }

    private void comando(String cmd) {
        irParaSemRecarregar();
        View tv = acharTerminal(original);
        if (!(tv instanceof com.termux.view.TerminalView)) return;
        com.termux.terminal.TerminalSession s = ((com.termux.view.TerminalView) tv).getCurrentSession();
        if (s != null) s.write(cmd + "\n");
        tv.requestFocus();
    }

    private void irParaSemRecarregar() {
        atual = 0;
        for (int i = 0; i < 4; i++) paginas[i].setVisibility(i == 0 ? View.VISIBLE : View.GONE);
        marcarAba();
    }

    private void abrirAbasDoTermux() {
        View d = acharGaveta(original);
        if (d instanceof androidx.drawerlayout.widget.DrawerLayout) {
            ((androidx.drawerlayout.widget.DrawerLayout) d).openDrawer(Gravity.LEFT);
        }
    }

    private View acharGaveta(View v) {
        if (v instanceof androidx.drawerlayout.widget.DrawerLayout) return v;
        if (v instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) {
                View r = acharGaveta(g.getChildAt(i));
                if (r != null) return r;
            }
        }
        return null;
    }

    private void menuComandos() {
        final String[] nomes = {"Aplicar o zip mais novo", "O que aconteceu (log)", "Último build", "Ligar a ponte da TV",
            "Abas do terminal", "Recolher/abrir o painel"};
        new AlertDialog.Builder(act)
            .setTitle("O que eu faço?")
            .setItems(nomes, (d, w) -> {
                if (w == 0) comando("aplicar");
                else if (w == 1) comando("nexa-log");
                else if (w == 2) comando("gh run list -R " + REPOS[0] + " -L 3");
                else if (w == 3) comando("ponte-tv");
                else if (w == 4) abrirAbasDoTermux();
                else {
                    painelAberto = !painelAberto;
                    act.getSharedPreferences("nexa_ui", 0).edit().putBoolean("painel_aberto", painelAberto).apply();
                    painelCorpo.setVisibility(painelAberto ? View.VISIBLE : View.GONE);
                }
            })
            .show();
    }

    // ---------- dados ----------
    private String saudacao() {
        int h = Calendar.getInstance().get(Calendar.HOUR_OF_DAY);
        return h < 12 ? "Bom dia" : h < 18 ? "Boa tarde" : "Boa noite";
    }

    private Set<String> aplicados() {
        Set<String> s = new HashSet<>();
        try (BufferedReader r = new BufferedReader(new java.io.FileReader(HOME + "/.nexa/aplicados.txt"))) {
            String l;
            while ((l = r.readLine()) != null) s.add(l.trim());
        } catch (Exception ignored) {
        }
        return s;
    }

    private List<File> zips() {
        File d = new File(Environment.getExternalStorageDirectory(), "Download");
        File[] fs = d.listFiles((dir, n) -> n.startsWith("nexa-") && n.endsWith(".zip"));
        List<File> l = new ArrayList<File>();
        if (fs != null) l.addAll(Arrays.asList(fs));
        l.sort((a, b) -> Long.compare(b.lastModified(), a.lastModified()));
        return l;
    }

    private int numeroDe(String prefixo, Set<String> ok) {
        int melhor = -1;
        for (String n : ok) {
            if (!n.startsWith(prefixo)) continue;
            try {
                melhor = Math.max(melhor, Integer.parseInt(n.substring(prefixo.length()).replace(".zip", "")));
            } catch (Exception ignored) {
            }
        }
        return melhor;
    }

    private void atualizarPainel() {
        new Thread(() -> {
            Set<String> ok = aplicados();
            int esperando = 0;
            for (File f : zips()) if (!ok.contains(f.getName())) esperando++;
            final int e = esperando;
            final int app = numeroDe("nexa-app-", ok), jar = numeroDe("nexa-jarvis-", ok);
            ui.post(() -> {
                stats[0].setText(app < 0 ? "—" : app + " ✓");
                stats[1].setText(jar < 0 ? "—" : jar + " ✓");
                stats[2].setText(e == 0 ? "em dia" : e + " novo" + (e > 1 ? "s" : ""));
                stats[2].setTextColor(e == 0 ? LIME : AMBAR);
                painelResumo.setText((e == 0 ? "tudo em dia" : e + " zip(s) esperando") + " · toque em mim");
            });
        }).start();
    }

    private void vigiarTeclado(View raiz) {
        raiz.getViewTreeObserver().addOnGlobalLayoutListener(() -> {
            try {
            Rect r = new Rect();
            raiz.getWindowVisibleDisplayFrame(r);
            int alto = raiz.getRootView().getHeight();
            boolean teclado = alto - r.bottom > alto * 0.2;
            int vis = teclado ? View.GONE : View.VISIBLE;
            if (nav.getVisibility() != vis) {
                nav.setVisibility(vis);
                if (fab != null && !fabEscondido) fab.setVisibility(vis);
                if (painelAberto) painelCorpo.setVisibility(vis);
            }
            } catch (Throwable ignored) {
            }
        });
    }

    // ---------- páginas ----------
    private LinearLayout novaLista(int pagina, String titulo, View.OnClickListener recarregar) {
        paginas[pagina].removeAllViews();
        ScrollView sv = new ScrollView(act);
        LinearLayout l = new LinearLayout(act);
        l.setOrientation(LinearLayout.VERTICAL);
        l.setPadding(dp(14), dp(18), dp(14), dp(18));
        LinearLayout topo = new LinearLayout(act);
        topo.setGravity(Gravity.CENTER_VERTICAL);
        ImageView nexi = new ImageView(act);
        nexi.setImageResource(com.termux.R.mipmap.nexa_launcher);
        topo.addView(nexi, new LinearLayout.LayoutParams(dp(34), dp(34)));
        TextView t = texto(titulo, 20, FG, true, false);
        t.setPadding(dp(10), 0, 0, 0);
        topo.addView(t, new LinearLayout.LayoutParams(0, -2, 1f));
        if (recarregar != null) topo.addView(botao("Atualizar", false, recarregar));
        l.addView(topo);
        sv.addView(l);
        paginas[pagina].addView(sv, new FrameLayout.LayoutParams(-1, -1));
        return l;
    }

    private void cartao(LinearLayout lista, int corPonto, String nome, String sub, String acao, View.OnClickListener clique) {
        cartao(lista, corPonto, nome, sub, acao, clique, null);
    }

    private void cartao(LinearLayout lista, int corPonto, String nome, String sub, String acao, View.OnClickListener clique, String link) {
        LinearLayout c = new LinearLayout(act);
        c.setGravity(Gravity.CENTER_VERTICAL);
        c.setPadding(dp(14), dp(12), dp(12), dp(12));
        c.setBackground(fundo(CARD, 18, Color.parseColor("#2A2E26")));
        View ponto = new View(act);
        ponto.setBackground(fundo(corPonto, 5, 0));
        c.addView(ponto, new LinearLayout.LayoutParams(dp(10), dp(10)));
        LinearLayout tx = new LinearLayout(act);
        tx.setOrientation(LinearLayout.VERTICAL);
        tx.setPadding(dp(12), 0, dp(8), 0);
        TextView n = texto(nome, 15, FG, true, true);
        n.setSingleLine(true);
        n.setEllipsize(TextUtils.TruncateAt.END);
        tx.addView(n);
        tx.addView(texto(sub, 13, DIM, false, false));
        c.addView(tx, new LinearLayout.LayoutParams(0, -2, 1f));
        if (acao != null) c.addView(botao(acao, true, clique), new LinearLayout.LayoutParams(-2, dp(38)));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.topMargin = dp(10);
        if (link != null) {
            c.setOnLongClickListener(v -> {
                try {
                    act.startActivity(new android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse(link)));
                } catch (Throwable ignored) {
                }
                return true;
            });
        }
        lista.addView(c, lp);
    }

    private static String horaLocal(String iso) {
        try {
            java.text.SimpleDateFormat in = new java.text.SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", java.util.Locale.US);
            in.setTimeZone(java.util.TimeZone.getTimeZone("UTC"));
            java.util.Date d = in.parse(iso);
            Calendar c = Calendar.getInstance();
            int hoje = c.get(Calendar.DAY_OF_YEAR);
            c.setTime(d);
            String hm = new java.text.SimpleDateFormat("HH:mm", java.util.Locale.US).format(d);
            if (c.get(Calendar.DAY_OF_YEAR) == hoje) return "hoje " + hm;
            return new java.text.SimpleDateFormat("dd/MM HH:mm", java.util.Locale.US).format(d);
        } catch (Throwable t) {
            return "";
        }
    }

    private void mostrarZips() {
        LinearLayout l = novaLista(1, "Zips", v -> mostrarZips());
        Set<String> ok = aplicados();
        List<File> fs = zips();
        if (fs.isEmpty()) {
            l.addView(texto("\nNenhum zip do NEXA em Downloads.\nSe tiver zip lá, rode termux-setup-storage.", 14, DIM, false, false));
            return;
        }
        int n = 0;
        for (File f : fs) {
            if (n++ >= 25) break;
            boolean feito = ok.contains(f.getName());
            String quando = android.text.format.DateUtils.getRelativeTimeSpanString(f.lastModified()).toString();
            cartao(l, feito ? LIME : AMBAR, f.getName().replace(".zip", ""), (feito ? "aplicado · " : "esperando · ") + quando,
                feito ? null : "Aplicar", v -> comando("aplicar " + f.getAbsolutePath()));
        }
    }

    private void mostrarBuilds() {
        LinearLayout l = novaLista(2, "Builds", v -> mostrarBuilds());
        TextView carregando = texto("\nBuscando no GitHub…", 14, DIM, false, false);
        l.addView(carregando);
        new Thread(() -> {
            List<String[]> runs = new ArrayList<>();
            String erro = null;
            for (String repo : REPOS) {
                try {
                    String out = rodar(PREFIX + "/bin/gh", "run", "list", "-R", repo, "-L", "6", "--json",
                        "databaseId,displayTitle,status,conclusion,createdAt,workflowName");
                    JSONArray a = new JSONArray(out.trim().isEmpty() ? "[]" : out);
                    for (int i = 0; i < a.length(); i++) {
                        JSONObject o = a.getJSONObject(i);
                        runs.add(new String[]{repo, o.optString("databaseId"), o.optString("workflowName"), o.optString("displayTitle"),
                            o.optString("status"), o.optString("conclusion"), o.optString("createdAt")});
                    }
                } catch (Exception ex) {
                    erro = "Não consegui falar com o GitHub (" + ex.getClass().getSimpleName() + "). Confira o gh auth status.";
                }
            }
            runs.sort((a, b) -> b[6].compareTo(a[6]));
            final String e = erro;
            ui.post(() -> {
                l.removeView(carregando);
                if (e != null && runs.isEmpty()) l.addView(texto("\n" + e, 14, ERRO, false, false));
                if (!runs.isEmpty()) l.addView(texto("Segure um cartão para abrir no navegador.", 12, DIM, false, false));
                for (String[] r : runs) {
                    boolean rodando = !"completed".equals(r[4]);
                    boolean ok = "success".equals(r[5]);
                    boolean cancelado = "cancelled".equals(r[5]) || "skipped".equals(r[5]);
                    boolean term = r[0].endsWith("nexa-terminal");
                    int cor = rodando ? AMBAR : ok ? LIME : cancelado ? DIM : ERRO;
                    String estado = rodando ? "compilando…" : ok ? "deu certo" : cancelado ? "cancelado" : "falhou";
                    String baixar = term
                        ? "rm -rf ~/storage/downloads/nexa-terminal; gh run download " + r[1] + " -R " + r[0] + " -n NEXA-Terminal -D ~/storage/downloads/nexa-terminal/ && termux-open ~/storage/downloads/nexa-terminal/*arm64-v8a*.apk"
                        : "rm -f ~/storage/downloads/NEXA.apk; gh run download " + r[1] + " -R " + r[0] + " --name NEXA-apk -D ~/storage/downloads/ && termux-open ~/storage/downloads/NEXA.apk";
                    cartao(l, cor, (term ? "NEXA Terminal" : "NEXA") + " · " + r[3], estado + " · " + horaLocal(r[6]), ok ? "Baixar" : "Ver",
                        v -> comando(ok ? baixar : "gh run view " + r[1] + " -R " + r[0]),
                        "https://github.com/" + r[0] + "/actions/runs/" + r[1]);
                }
            });
        }).start();
    }

    private void mostrarProjetos() {
        LinearLayout l = novaLista(3, "Projetos", null);
        File[] fs = new File(HOME).listFiles(f -> f.isDirectory() && !f.getName().startsWith(".") && !f.getName().equals("storage"));
        List<File> ds = new ArrayList<File>();
        if (fs != null) ds.addAll(Arrays.asList(fs));
        ds.sort((a, b) -> Long.compare(b.lastModified(), a.lastModified()));
        for (File d : ds) {
            boolean git = new File(d, ".git").exists();
            String quando = android.text.format.DateUtils.getRelativeTimeSpanString(d.lastModified()).toString();
            cartao(l, git ? LIME : DIM, d.getName(), (git ? "git · " : "pasta · ") + "mexido " + quando, "Abrir",
                v -> comando("cd ~/" + d.getName() + " && ls"));
        }
    }

    private String rodar(String... cmd) throws Exception {
        ProcessBuilder pb = new ProcessBuilder(cmd);
        Map<String, String> env = pb.environment();
        env.put("HOME", HOME);
        env.put("PREFIX", PREFIX);
        env.put("PATH", PREFIX + "/bin");
        env.put("TMPDIR", PREFIX + "/tmp");
        env.put("LANG", "en_US.UTF-8");
        pb.redirectErrorStream(false);
        Process p = pb.start();
        StringBuilder sb = new StringBuilder();
        try (BufferedReader r = new BufferedReader(new InputStreamReader(p.getInputStream()))) {
            String l;
            while ((l = r.readLine()) != null) sb.append(l).append('\n');
        }
        p.waitFor();
        return sb.toString();
    }
}
