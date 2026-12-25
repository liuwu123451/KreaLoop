using System;
using System.IO;
using System.Threading;
using System.Windows;
using System.Windows.Controls;
using System.Windows.Media;
using System.Windows.Media.Imaging;
using System.Windows.Threading;

internal static class GrabFrames
{
    [STAThread]
    private static int Main(string[] args)
    {
        var path = args[0];
        var outDir = args[1];
        Directory.CreateDirectory(outDir);
        var app = new Application();
        var opened = new ManualResetEvent(false);
        var element = new MediaElement
        {
            LoadedBehavior = MediaState.Manual,
            ScrubbingEnabled = true,
            Stretch = Stretch.Fill,
        };
        Action<string> log = delegate(string line)
        {
            File.AppendAllText(Path.Combine(outDir, "grab-log.txt"), line + Environment.NewLine);
        };
        element.MediaOpened += delegate { log("opened"); opened.Set(); };
        element.MediaFailed += delegate(object sender, ExceptionRoutedEventArgs e)
        {
            log("failed " + e.ErrorException);
            opened.Set();
        };
        log("starting");
        var window = new Window
        {
            Width = 16,
            Height = 16,
            WindowStyle = WindowStyle.None,
            ShowInTaskbar = false,
            ShowActivated = false,
            Opacity = 0,
            Content = element,
        };
        window.Show();
        element.Source = new Uri(path);
        var frame = new DispatcherFrame();
        var timer = new DispatcherTimer { Interval = TimeSpan.FromSeconds(8) };
        timer.Tick += delegate { frame.Continue = false; timer.Stop(); };
        element.MediaOpened += delegate { frame.Continue = false; };
        element.MediaFailed += delegate { frame.Continue = false; };
        timer.Start();
        Dispatcher.PushFrame(frame);
        int width = element.NaturalVideoWidth;
        int height = element.NaturalVideoHeight;
        log("size " + element.NaturalVideoWidth + "x" + element.NaturalVideoHeight + " openedWait=" + opened.WaitOne(0));
        if (width <= 0 || height <= 0) return 1;
        window.Width = width;
        window.Height = height;
        var duration = element.NaturalDuration.HasTimeSpan
            ? element.NaturalDuration.TimeSpan
            : TimeSpan.FromSeconds(6);
        double[] points = { 0.02, 0.12, 0.25, 0.4, 0.55, 0.7, 0.85, 0.96 };
        for (int i = 0; i < points.Length; i++)
        {
            element.Position = TimeSpan.FromMilliseconds(duration.TotalMilliseconds * points[i]);
            element.Play();
            Pump(180);
            element.Pause();
            Pump(80);
            var bitmap = new RenderTargetBitmap(width, height, 96, 96, PixelFormats.Pbgra32);
            bitmap.Render(element);
            var encoder = new PngBitmapEncoder();
            encoder.Frames.Add(BitmapFrame.Create(bitmap));
            var dest = Path.Combine(outDir, "vframe-" + i + ".png");
            using (var stream = File.Create(dest)) encoder.Save(stream);
            Console.WriteLine(dest);
        }
        window.Close();
        return 0;
    }

    private static void Pump(int milliseconds)
    {
        var end = DateTime.UtcNow.AddMilliseconds(milliseconds);
        while (DateTime.UtcNow < end)
        {
            Dispatcher.CurrentDispatcher.Invoke(DispatcherPriority.Background, new Action(delegate { }));
            Thread.Sleep(15);
        }
    }
}
