package com.example.floatwin;
import android.content.Context;
import android.graphics.*;
import java.io.IOException;
import java.util.*;
import java.util.concurrent.*;

// ฉากเพลง Shucks: ตัวละคร ฉาก กล้อง และจังหวะสลับ สร้างจากไฟล์ของม็อด + วิดีโอคัตซีน
class Shucks {
  static final float BEAT = 60f / 195, ROOM = 34.8f, RUN = 338.2f, END = 382.7f, TEXT = 299.15f, LIT = 35.65f;
  static final String[] DIR = {"left", "down", "up", "right"};
  static final String[] VIDEO = {"door", "lyric", "bitch", "end"};
  static final float[][] WHEN = {{0, 4.8f}, {277.4f, 298.85f}, {337.5f, 340.15f}, {END, END + 79.6f}};
  static final int BUDGET = 110 << 20;  // แรมสูงสุดที่ใช้เก็บภาพ

  static class Frame { String file; int x, y, w, h; }
  static class Anim { float fps; final ArrayList<Frame> frames = new ArrayList<>(); float length() { return frames.size() / fps; } }
  static class Piece { String stage, name; int z; Anim anim = new Anim(); }
  static class Actor { int at, x, y, z; String who; }

  final Context context;
  final List<String[]> notes, cam;
  final Paint paint = new Paint(Paint.FILTER_BITMAP_FLAG);
  final HashMap<String, Anim> anims = new HashMap<>();
  final ArrayList<Piece> pieces = new ArrayList<>();
  final ArrayList<Actor>[] slots = newSlots();
  final ArrayList<String[]> stages = new ArrayList<>();
  final LinkedHashMap<String, Bitmap> cache = new LinkedHashMap<>(64, 0.75f, true);
  final HashSet<String> loaded = new HashSet<>();  // ตัวละครที่สั่งโหลดล่วงหน้าแล้ว
  final ExecutorService loader = Executors.newSingleThreadExecutor(r -> { Thread t = new Thread(r); t.setDaemon(true); return t; });
  long bytes;
  float intro = 1e9f;
  final boolean roblox;

  @SuppressWarnings("unchecked")
  static ArrayList<Actor>[] newSlots() { return new ArrayList[] {new ArrayList<>(), new ArrayList<>(), new ArrayList<>()}; }

  Shucks(Context c, boolean roblox) {
    context = c;
    this.roblox = roblox;
    try {
      notes = Stage.table(c, "shucks/opp.txt");
      cam = Stage.table(c, "shucks/cam.txt");
      HashMap<String, Piece> props = new HashMap<>();
      ArrayList<String[]> lines = new ArrayList<>(Stage.table(c, "shucks/scene.txt"));
      if (roblox) lines.addAll(Stage.table(c, "shucks/roblox.txt"));
      for (String[] p : lines) {
        if (p[0].equals("s")) stages.add(p);
        else if (p[0].equals("i")) intro = number(p[1]) / 1000f;
        else if (p[0].equals("c")) {
          Actor a = new Actor();
          a.at = number(p[1]); a.who = p[3]; a.x = number(p[4]); a.y = number(p[5]); a.z = number(p[6]);
          slots[number(p[2])].add(a);
        } else if (p[0].equals("f")) {
          String key = p[1] + " " + p[2];
          if (!anims.containsKey(key)) anims.put(key, new Anim());
          Anim a = anims.get(key);
          a.fps = Float.parseFloat(p[3]);
          a.frames.add(frame(p, 4));
        } else if (p[0].equals("p")) {
          String key = p[1] + " " + p[2];
          Piece q = props.get(key);
          if (q == null) {
            q = new Piece(); q.stage = p[1]; q.name = p[2]; q.z = number(p[3]); q.anim.fps = number(p[4]);
            props.put(key, q); pieces.add(q);
          }
          q.anim.frames.add(frame(p, 5));
        }
      }
      // ตัวที่โดนมัดแขนติดกำแพง (rose) เป็น ninja ทั้งตอนร้อง โดนตัด และหลังโดนตัด (อยู่ได้ทั้งช่อง 0 และ 1)
      if (roblox) for (int i = 0; i < 2; i++) for (Actor a : slots[i]) {
        if (a.who.equals("rosef")) a.who = "ninja";
        else if (a.who.equals("roseshut")) { a.who = "ninjashut"; a.x -= 21; a.y -= 52; }  // ให้อยู่ตำแหน่งเดียวกับตอนร้อง
        else if (a.who.equals("rose-dead")) { a.who = "ninjadead"; a.x -= 4; a.y -= 82; }
      }
      // เวอร์ชัน Roblox: เปลี่ยนเฉพาะช่วงขาวดำ (shama) กับช่วงโดนมัดร้องปกติ (marvinc) ช่วงเก้าอี้ (marvinchair) ช่วงตัดฉาก (marin) และช่วงหลังตัดฉาก (marvin)
      if (roblox) for (Actor a : slots[2]) {
        if (a.who.equals("shama")) a.who = "robloxk";
        else if (a.who.equals("marvinc")) a.who = "robloxc";
        else if (a.who.equals("marvin")) { a.who = "robloxc"; a.x = 2088; a.y = 170; }  // หลังตัดฉากจบ (3:23) ยืนตำแหน่งเดิมของตัว Roblox
        else if (a.who.equals("marin")) a.who = "robloxm";         // ช่วงตัดฉาก 3:05 มีอนิเมชั่น
        else if (a.who.equals("marvinchair")) a.who = "robloxs";   // ช่วงนั่งเก้าอี้
        else if (a.who.equals("marvinrun")) a.who = "robloxr";     // ช่วงวิ่ง
      }
    } catch (IOException e) { throw new RuntimeException(e); }
  }

  static int number(String s) { return Integer.parseInt(s); }

  static Frame frame(String[] p, int i) {
    Frame f = new Frame();
    f.file = p[i]; f.x = number(p[i + 1]); f.y = number(p[i + 2]); f.w = number(p[i + 3]); f.h = number(p[i + 4]);
    return f;
  }

  static int video(float s) {
    for (int i = 0; i < WHEN.length; i++) if (s >= WHEN[i][0] && s < WHEN[i][1]) return i;
    return -1;
  }

  // หน้าต่างขยายตอนเล่นวิดีโอ
  static float growth(float s) {
    int v = video(s);
    return v < 0 ? 0 : Math.max(0, Math.min(1, Math.min(s - WHEN[v][0] + (v == 0 ? 1 : 0), WHEN[v][1] - s) / 0.5f));
  }

  // โยกหน้าต่างช่วงเก้าอี้และช่วงวิ่ง
  static void window(float s, Motion m) {
    float q = video(s) >= 0 ? 0 : s >= RUN && s < END ? 1 : s >= TEXT + 4 && s < RUN ? 0.5f : 0;
    float beat = s / BEAT;
    m.u = (float) Math.sin(beat * Math.PI / 8) * 0.8f * q;
    m.v = (float) Math.sin(beat * Math.PI / 2) * 0.3f * q;
    m.angle = (float) Math.sin(beat * Math.PI / 4) * 5 * q;
    m.size = 1 - 0.2f * q;
  }

  Bitmap open(String name) {
    synchronized (cache) {
      Bitmap b = cache.get(name);
      if (b != null) return b;
    }
    Bitmap b;
    try { b = Stage.image(context, "shucks/" + name); }
    catch (IOException e) { return null; }
    if (b == null) return null;
    synchronized (cache) {
      Bitmap old = cache.put(name, b);
      bytes += b.getByteCount() - (old == null ? 0 : old.getByteCount());
      Iterator<Map.Entry<String, Bitmap>> it = cache.entrySet().iterator();
      while (bytes > BUDGET && cache.size() > 1 && it.hasNext()) {
        Bitmap gone = it.next().getValue();
        if (gone == b) continue;
        bytes -= gone.getByteCount();
        it.remove();
      }
    }
    return b;
  }

  // โหลดภาพท่าร้องของตัวละครที่กำลังจะออกมาไว้ก่อน กันกระตุก
  void preload(String who) {
    if (!loaded.add(who)) return;
    ArrayList<String> files = new ArrayList<>();
    for (String kind : new String[] {"idle", "left", "down", "up", "right"}) {
      Anim a = anims.get(who + " " + kind);
      if (a == null || a.frames.size() > 40) continue;  // แอนิเมชันยาวโหลดทีละเฟรมตอนเล่น
      for (Frame f : a.frames) files.add(f.file);
    }
    loader.execute(() -> { for (String f : files) open(f); });
  }

  void put(Canvas c, Frame f, float dx, float dy) {
    Bitmap b = open(f.file);
    if (b != null) c.drawBitmap(b, null, new RectF(dx + f.x, dy + f.y, dx + f.x + f.w, dy + f.y + f.h), paint);
  }

  void full(Canvas c, Bitmap b, float l, float t, float w, float h) {
    if (b != null) c.drawBitmap(b, null, new RectF(l, t, l + w, t + h), paint);
  }

  static Actor current(ArrayList<Actor> list, float s) {
    Actor now = list.get(0);
    for (Actor a : list) if (a.at <= s * 1000) now = a;
    return now;
  }

  // ท่ายืน: เล่นจนจบแล้วเริ่มใหม่ตรงจังหวะถัดไป
  static float rest(Anim a, float since) {
    float loop = Math.max(1, (float) Math.ceil(a.length() / BEAT - 0.05f)) * BEAT;
    return since % loop;
  }

  void actor(Canvas c, int slot, Actor a, float s, int pose, float held, boolean miss) {
    float from = a.at / 1000f, since = s - from;
    String kind = "idle";
    if (slot == 1) {  // คู่แข่งร้องตามโน้ตของม็อด
      for (String[] n : notes) {
        float at = number(n[0]) / 1000f;
        if (at > s) break;
        float until = at + Math.max(number(n[2]) / 1000f, 0.47f);
        if (s < until) { kind = DIR[number(n[1])]; since = s - at; }
        else { kind = "idle"; since = s - Math.max(until, from); }
      }
    } else if (slot == 2 && pose >= 0) {
      kind = DIR[pose]; since = held;
      if (miss && anims.containsKey(a.who + " m" + kind)) kind = "m" + kind;
      else if (miss) paint.setAlpha(150);
    }
    if (slot == 2 && pose < 0 && s >= intro && anims.containsKey(a.who + " intro")
        && s - intro < anims.get(a.who + " intro").length()) { kind = "intro"; since = s - intro; }
    Anim m = anims.get(a.who + " " + kind);
    if (m == null) { m = anims.get(a.who + " idle"); kind = "idle"; since = s - from; }
    if (m != null) {
      if (kind.equals("idle")) since = rest(m, Math.max(0, since));
      put(c, m.frames.get(Math.max(0, Math.min((int) (since * m.fps), m.frames.size() - 1))), a.x, a.y);
    }
    paint.setAlpha(255);
  }

  // ปรับสีตามจังหวะในสคริปต์ม็อด: ความคมชัด ความสว่าง ความสด
  void grade(float s) {
    float con = 30, bri = 0, sat = -10;
    if (s >= 339.7f) { con = 35; bri = 3; sat = 7; }
    else if (s >= TEXT) { con = 50; bri = -30; sat = 30; }
    else if ((s >= 100.9f && s < 113.2f) || (s >= 237.5f && s < 274.46f)) { con = 100; bri = -50; sat = 50; }
    ColorMatrix m = new ColorMatrix();
    m.setSaturation(1 + sat / 100);
    float a = 1 + con / 200, b = 128 * (1 - a) + bri;
    m.postConcat(new ColorMatrix(new float[] {a, 0, 0, 0, b, 0, a, 0, 0, b, 0, 0, a, 0, b, 0, 0, 0, 1, 0}));
    paint.setColorFilter(video(s) >= 0 ? null : new ColorMatrixColorFilter(m));
  }

  void draw(Canvas c, RectF r, float s, int pose, float held, boolean miss) {
    grade(s);
    c.save();
    c.clipRect(r);
    paint.setColor(0xff000000);
    c.drawRect(r, paint);
    int v = video(s);
    if (v >= 0) {
      Bitmap b = open(String.format(Locale.US, "v/%s_%04d.webp", VIDEO[v], (int) ((s - WHEN[v][0]) * 10)));
      if (b != null) {
        float k = Math.min(r.width() / b.getWidth(), r.height() / b.getHeight());
        float w = b.getWidth() * k, h = b.getHeight() * k;
        full(c, b, r.centerX() - w / 2, r.centerY() - h / 2, w, h);
      }
      c.restore();
      return;
    }
    String stage = "shucks";
    for (String[] p : stages) if (number(p[1]) <= s * 1000) stage = p[2];
    String[] view = cam.get(Math.max(0, Math.min(cam.size() - 1, (int) (s * 20))));
    float zoom = number(view[2]) / 1000f;
    float k = Math.max(r.width() / (1280 / zoom), r.height() / (720 / zoom));

    Actor[] actors = new Actor[3];
    for (int i = 0; i < 3; i++) {
      actors[i] = current(slots[i], s);
      preload(actors[i].who);
      preload(current(slots[i], s + 6).who);
    }

    c.save();
    c.translate(r.centerX(), r.centerY());
    c.scale(k, k);
    c.translate(-number(view[0]), -number(view[1]));
    // วาดเรียงตามลำดับชั้น ฉากกับตัวละครปนกัน
    ArrayList<int[]> order = new ArrayList<>();
    for (int i = 0; i < pieces.size(); i++) if (pieces.get(i).stage.equals(stage)) order.add(new int[] {pieces.get(i).z, i, 0});
    for (int i = 0; i < 3; i++) order.add(new int[] {actors[i].z, i, 1});
    Collections.sort(order, (x, y) -> Integer.compare(x[0], y[0]));
    for (int[] item : order) {
      if (item[2] == 1) { actor(c, item[1], actors[item[1]], s, pose, held, miss); continue; }
      Piece q = pieces.get(item[1]);
      String n = q.name;
      if (roblox && n.equals("marvinrunlegs")) continue;   // ใช้ขาของตัว Roblox แทน
      if (stage.equals("shucks") && s < LIT && (n.equals("bg") || n.equals("op") || n.equals("shit") || n.equals("light") || n.equals("dark"))) continue;
      Frame f = q.anim.frames.get(q.anim.fps > 0 ? (int) (s * q.anim.fps) % q.anim.frames.size() : 0);
      float dx = 0, dy = 0;
      if (n.equals("red")) { dx = number(view[5]) + 165; dy = number(view[6]) + 2910; }
      if (n.equals("shucks")) { dx = number(view[7]) - 790; dy = number(view[8]) - 1164; }
      // ข้ามชิ้นที่อยู่นอกจอ จะได้ไม่ต้องโหลด
      float left = f.x + dx - number(view[0]), top = f.y + dy - number(view[1]);
      if (left * k > r.width() / 2 || top * k > r.height() / 2 || (left + f.w) * k < -r.width() / 2 || (top + f.h) * k < -r.height() / 2) continue;
      put(c, f, dx, dy);
    }
    c.restore();

    paint.setColorFilter(null);
    int flash = number(view[3]), fade = number(view[4]);
    if (flash > 0) c.drawColor(Color.argb(flash, 255, 255, 255));
    if (fade > 0) c.drawColor(Color.argb(fade, 0, 0, 0));
    c.restore();
  }
}
