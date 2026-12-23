using System;
using System.Collections.Generic;
using System.Globalization;
using System.IO;
using System.Windows;
using System.Windows.Media;

/// Start animation: a field of logic cells, a small figure that lights up VIVADO letter by letter, signals on the routing wires.
/// The line at the bottom shows what really happens at that moment (the launcher writes it to a small status file).
class Splash : FrameworkElement
{
    const int COLS = 42, ROWS = 13; const double P = 19, W = 880, H = 414, GX = (W - COLS * P) / 2, GY = 52;
    static readonly string[] FONT = { "10001 10001 10001 10001 01010 01010 00100", "111 010 010 010 010 010 111", "01110 10001 10001 11111 10001 10001 10001", "11110 10001 10001 10001 10001 10001 11110", "01110 10001 10001 10001 10001 10001 01110" };
    static readonly int[] WORD = { 0, 1, 0, 2, 3, 4 };
    static Color C(int h) { return Color.FromRgb((byte)(h >> 16), (byte)(h >> 8), (byte)h); }
    static Color Mix(Color a, Color b, double k) { k = Math.Max(0, Math.Min(1, k)); return Color.FromRgb((byte)(a.R + (b.R - a.R) * k), (byte)(a.G + (b.G - a.G) * k), (byte)(a.B + (b.B - a.B) * k)); }
    static readonly Color BG = C(0x1F1E1D), CELL = C(0x2A2927), RAM = C(0x33302C), CLAY = C(0xD97757), CREAM = C(0xFAF9F5), BLUE = C(0x6A9BCC), OLIVE = C(0x8FA36C), GREY = C(0x9C9A92);
    static Brush B(Color c, double a = 1) { var b = new SolidColorBrush(c) { Opacity = a }; b.Freeze(); return b; }
    static double Ss(double a, double b, double x) { x = Math.Max(0, Math.Min(1, (x - a) / (b - a))); return x * x * (3 - 2 * x); }

    readonly int[,] letter = new int[COLS, ROWS]; readonly double[] cx = new double[6]; readonly double top;
    class Net { public Point[] p; public double len, t0; public Color c; }
    readonly List<Net> nets = new List<Net>(); DateTime start = DateTime.MaxValue; // set when the window is really visible
    readonly string status; readonly double expected;
    double done = -1; string line = "Starting Vivado"; int step = 0; DateTime polled = DateTime.MinValue;
    readonly Brush[] ramp = new Brush[65], ram = new Brush[65], glow = new Brush[33];
    readonly Typeface ui = new Typeface("Microsoft YaHei UI"), head = new Typeface(new FontFamily("Georgia"), FontStyles.Normal, FontWeights.Normal, FontStretches.Normal);
    readonly Action close;

    public Splash(string statusFile, double seconds, Action closed)
    {
        status = statusFile; expected = Math.Max(6, seconds); close = closed; Width = W; Height = H;
        int x = 2;
        for (int i = 0; i < 6; i++)
        {
            var rows = FONT[WORD[i]].Split(' '); int w = rows[0].Length;
            for (int r = 0; r < 7; r++) for (int k = 0; k < w; k++) if (rows[r][k] == '1') letter[x + k, r + 4] = i + 1;
            cx[i] = GX + (x + w / 2.0) * P; x += w + 2;
        }
        top = GY + 4 * P;
        for (int i = 0; i <= 64; i++) { ramp[i] = B(Mix(CELL, CLAY, i / 64.0)); ram[i] = B(Mix(RAM, CLAY, i / 64.0)); }
        for (int i = 0; i <= 32; i++) glow[i] = B(CLAY, i / 32.0 * .30);
        var rnd = new Random(5); Color[] cs = { CLAY, BLUE, CREAM, OLIVE };
        for (int i = 0; i < 15; i++)
        {   // wires between the rows of cells, above and below the word
            bool up = i % 2 == 0; int r0 = up ? rnd.Next(0, 3) : rnd.Next(12, ROWS + 1), r1 = up ? rnd.Next(1, 4) : rnd.Next(12, ROWS + 1);
            double y0 = GY + r0 * P - 1, y1 = GY + r1 * P - 1; int a = rnd.Next(0, COLS / 2), m = a + rnd.Next(4, 14), e = Math.Min(COLS, m + rnd.Next(5, 16));
            var n = new Net { p = new[] { new Point(GX + a * P - 1, y0), new Point(GX + m * P - 1, y0), new Point(GX + m * P - 1, y1), new Point(GX + e * P - 1, y1) }, t0 = .5 + i * .22, c = cs[i % 4] };
            for (int k = 1; k < 4; k++) n.len += (n.p[k] - n.p[k - 1]).Length; nets.Add(n);
        }
        CompositionTarget.Rendering += (s, e) => InvalidateVisual();
    }

    // ---- the figure: lands on letter i at LAND + i * BEAT, afterwards it walks back and forth
    const double LAND = .85, BEAT = .5;
    double Walk(int n) { int k = n % 10; return n < 6 ? cx[n] : cx[k < 6 ? k : 10 - k]; }
    void Text(DrawingContext d, string s, double x, double y, double size, Brush b, Typeface f, TextAlignment al = TextAlignment.Left)
    {
        var t = new FormattedText(s, CultureInfo.CurrentCulture, FlowDirection.LeftToRight, f, size, b) { TextAlignment = al }; d.DrawText(t, new Point(x, y));
    }
    static Point At(Net n, double s)
    {
        for (int k = 1; k < 4; k++) { double l = (n.p[k] - n.p[k - 1]).Length; if (s <= l) return n.p[k - 1] + (n.p[k] - n.p[k - 1]) * (l > 0 ? s / l : 0); s -= l; }
        return n.p[3];
    }

    void Poll()
    {
        if ((DateTime.Now - polled).TotalMilliseconds < 120) return; polled = DateTime.Now;
        try { var q = File.ReadAllText(status).Split('|'); int s; if (q.Length == 2 && int.TryParse(q[0], out s)) { step = s; line = q[1]; } } catch (Exception) { }
        if (step >= 9 && done < 0) done = Math.Max(0, (DateTime.Now - start).TotalSeconds);
    }

    protected override void OnRender(DrawingContext d)
    {
        double t = Math.Max(0, (DateTime.Now - start).TotalSeconds); Poll(); double quit = done < 0 ? 0 : Math.Max(done, 3.9);
        if (done >= 0 && t > quit + .55) { close(); return; }
        if (done >= 0) Opacity = 1 - Ss(quit + .1, quit + .5, t);
        d.DrawRoundedRectangle(B(BG), new Pen(B(C(0x45423E)), 1), new Rect(.5, .5, W - 1, H - 1), 14, 14);
        int n = (int)Math.Floor((t - LAND) / BEAT); double since = t - LAND - Math.Max(n, 0) * BEAT; // hops so far
        // cells: idle shimmer, wave of every landing, lit letters
        for (int c = 0; c < COLS; c++) for (int r = 0; r < ROWS; r++)
        {
            double x = GX + c * P, y = GY + r * P, show = Ss(0, .45, t - (c * .008 + Math.Abs(r - 6) * .03)), v = .05 + .05 * Math.Sin(c * 1.7 + r * 2.3 + t * 1.6); int l = letter[c, r];
            for (int k = Math.Max(0, n - 2); k <= n; k++)
            {
                double a = t - LAND - k * BEAT; if (a < 0) continue;
                double dx = x + P / 2 - Walk(k), dy = (y + P / 2 - top) * 1.15, w = Math.Sqrt(dx * dx + dy * dy) - a * 330; v += .55 * Math.Exp(-w * w / 900) * Math.Exp(-a * 2.6);
            }
            if (l > 0) { double a = t - LAND - (l - 1) * BEAT; if (a > 0) v = Math.Max(v, .92 - .10 * Math.Sin(t * 2.2 - c * .22) + .5 * Math.Exp(-a * 5)); }
            v = Math.Max(0, Math.Min(1, v)); double s = (P - 3) * show, o = (P - 3 - s) / 2; bool col = c % 11 == 7; var rect = new Rect(x + o, y + o, s, s);
            if (s <= .5) continue;
            if (l > 0 && v > .6) d.DrawRoundedRectangle(glow[(int)(32 * v)], null, new Rect(rect.X - 3.5, rect.Y - 3.5, s + 7, s + 7), 5, 5);
            d.DrawRoundedRectangle((col ? ram : ramp)[(int)(64 * v)], null, rect, 2.5, 2.5);
        }
        // wires and the signals on them
        foreach (var q in nets)
        {
            double g = Ss(0, 1, (t - q.t0) / .7) * q.len; if (g <= 0) continue;
            var pen = new Pen(B(q.c, .55), 1.4) { StartLineCap = PenLineCap.Round, EndLineCap = PenLineCap.Round }; double left = g;
            for (int k = 1; k < 4 && left > 0; k++) { double l = (q.p[k] - q.p[k - 1]).Length; if (l > 0) d.DrawLine(pen, q.p[k - 1], q.p[k - 1] + (q.p[k] - q.p[k - 1]) * Math.Min(1, left / l)); left -= l; }
            if (t > q.t0 + .8) { double s = (t * 170 + q.t0 * 300) % (q.len + 120); if (s < q.len) for (int k = 0; k < 7; k++) d.DrawEllipse(B(q.c, .9 - k * .12), null, At(q, Math.Max(0, s - k * 4)), 2.6 - k * .25, 2.6 - k * .25); }
            d.DrawEllipse(B(q.c, .9), null, q.p[0], 2.2, 2.2); if (g >= q.len) d.DrawEllipse(B(q.c, .9), null, q.p[3], 2.2, 2.2);
        }
        Figure(d, t, n, since);
        double tx = Ss(.3, .9, t), by = GY + ROWS * P + 64, bw = COLS * P - 3;
        Text(d, "Vivado 2022.1", GX, GY + ROWS * P + 24, 21, B(CREAM, tx), head); Text(d, line, GX + bw, GY + ROWS * P + 29, 13, B(GREY, tx), ui, TextAlignment.Right);
        double u = Math.Min(1, t / expected), pr = done >= 0 ? 1 : .95 * (1 - Math.Pow(1 - u, 1.6));
        d.DrawRoundedRectangle(B(C(0x34322F)), null, new Rect(GX, by, bw, 4), 2, 2); d.DrawRoundedRectangle(B(CLAY), null, new Rect(GX, by, Math.Max(4, bw * pr), 4), 2, 2);
    }

    void Figure(DrawingContext d, double t, int n, double since)
    {
        double x, y, sq = 0, ground = top - 1; const double U = 3.1;
        if (n < 0) { if (t < LAND - .55) return; double u = Math.Max(0, 1 - (LAND - t) / .55); x = cx[0]; y = ground - 210 * (1 - u * u); sq = -.10; }
        else
        {
            double air = BEAT * .62, wait = BEAT - air; x = Walk(n); y = ground; sq = .30 * Math.Exp(-since * 11) * Math.Cos(since * 26);
            if (since > wait) { double u = (since - wait) / air; x = Walk(n) + (Walk(n + 1) - Walk(n)) * u; y = ground - 4 * 44 * u * (1 - u); sq = -.10 * Math.Sin(Math.PI * u); }
            else if (since > wait * .6) sq += .16 * (since - wait * .6) / (wait * .4);
        }
        double w = U * (1 + sq * .55), h = U * (1 - sq); Brush body = B(CLAY), dark = B(C(0x2A1712)), side = B(C(0xB95F43));
        Action<Brush, double, double, double, double> R = (b, a, c, e, f) => d.DrawRectangle(b, null, new Rect(x + a * w, y - (c + f) * h, e * w, f * h));
        d.DrawEllipse(B(Colors.Black, .30 * Math.Exp(-(ground - y) / 40)), null, new Point(x, ground), 20, 3);
        bool jump = n >= 0 && since > BEAT * .38; double lg = jump ? 1.4 : 2, arm = jump ? 1.5 : 0;
        foreach (var k in new[] { -5.0, -2.7, 1.7, 4.0 }) R(side, k, 0, 1.1, lg + .3);
        R(side, -7.6, 4 + arm, 1.8, 2.2); R(side, 5.8, 4 + arm, 1.8, 2.2); R(body, -6, 2, 12, 7.6);
        bool blink = t % 2.7 < .12; double look = n < 0 ? 0 : Walk(n + 1) > Walk(n) ? .7 : -.7;
        R(dark, -3.4 + look, blink ? 6 : 5, 1.2, blink ? .5 : 2.4); R(dark, 2.2 + look, blink ? 6 : 5, 1.2, blink ? .5 : 2.4);
        if (n < 0 || since >= .4) return;
        var rnd = new Random(n * 7 + 3);
        for (int k = 0; k < 9; k++)
        {
            double a = Math.PI * rnd.NextDouble(), v = 50 + 70 * rnd.NextDouble(), px = Walk(n) + Math.Cos(a) * v * since * 1.6, py = ground - Math.Sin(a) * v * since * 1.3 + 260 * since * since, z = 4 * (1 - since / .4);
            d.DrawRectangle(B(k % 3 == 0 ? CREAM : CLAY, .9), null, new Rect(px - z / 2, py - z / 2, z, z));
        }
    }

    /// Runs the window until the status file says "9|..."; "seconds" is the measured time of the last start.
    public static void Run(string statusFile, double seconds)
    {
        var w = new Window { WindowStyle = WindowStyle.None, AllowsTransparency = true, Background = Brushes.Transparent, ShowInTaskbar = false, ResizeMode = ResizeMode.NoResize, SizeToContent = SizeToContent.WidthAndHeight, WindowStartupLocation = WindowStartupLocation.CenterScreen, Topmost = true, Title = "Vivado start", UseLayoutRounding = true };
        var me = new Splash(statusFile, seconds, () => w.Close()); w.Content = me; w.ContentRendered += (s, e) => me.start = DateTime.Now; w.MouseLeftButtonDown += (s, e) => { w.Topmost = false; w.DragMove(); };
        w.KeyDown += (s, e) => { if (e.Key == System.Windows.Input.Key.Escape) w.Close(); };
        new Application().Run(w);
    }
}
