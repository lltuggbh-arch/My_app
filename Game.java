package com.example.floatwin;
import android.content.Context;
import android.graphics.*;
import android.media.*;
import android.os.SystemClock;
import android.view.MotionEvent;
import android.view.View;
import java.util.ArrayList;

// เกมกดลูกศรตามจังหวะ เพลง: Paranoia (assets/), Silly Billy (assets/silly/), Shucks (assets/shucks/), Suffering Siblings (assets/ssv3/), Come Along With Me (assets/cawm/)
public class Game extends View {
  static final float LEAD = 2f, BEAT = 0.5f, TRAVEL = 0.47f;
  static class Note { float t, len; int lane; boolean done, alt; int kind, home; Note(float t, int l, float len) { this.t = t; lane = l; this.len = len; } }

  final ArrayList<Note> notes = new ArrayList<>();
  final Stage stage;  // ฉาก Paranoia (null ถ้าเล่นเพลงอื่น)
  final Silly silly;  // ฉาก Silly Billy (null ถ้าเล่นเพลงอื่น)
  final Shucks shucks;  // ฉาก Shucks (null ถ้าเล่นเพลงอื่น)
  final Ssv3 ssv;  // ฉาก Suffering Siblings (null ถ้าเล่นเพลงอื่น)
  final Cawm cawm;  // ฉาก Come Along With Me (null ถ้าเล่นเพลงอื่น)
  float lostAt;  // เวลาที่แพ้ (ใช้กับฉากตาย)
  NoParty party;  // ฉาก No Party (null ถ้าเล่นเพลงอื่น)
  final String folder;
  boolean alt;  // โน้ตล่าสุดใช้ท่าพิเศษ
  final Motion motion = new Motion();
  final Matrix move = new Matrix(), undo = new Matrix();  // การขยับของหน้าต่างใหญ่
  float poseStart;
  boolean missed;  // ท่าปัจจุบันเป็นท่าพลาด
  final Runnable exit;
  final java.util.function.Consumer<Boolean> turn;  // สั่งหมุนจอ: true = แนวนอน
  final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
  final Skin skin;
  // หลอดเลือดและหน้าตัวละครของ Shucks: [0] = ช่วงขาวดำต้นเพลง, [1] = หลังจากนั้น
  final Bitmap[] bars = new Bitmap[2];
  Bitmap iconShade, iconMarv, iconDetg, iconDad, iconDuet;
  float shownHealth = 50;  // ค่าที่วาด ไล่ตามเลือดจริงให้ลื่น
  final Combo pops;  // ป้ายความแม่น เลขคอมโบ และนับถอยหลัง
  // ปุ่มแทรกตรงกลาง (เฉพาะ Shucks Roblox): เริ่มด้วยปุ่มกลาง (4) พลาดครบแล้วเปลี่ยนเป็นลูกศรคู่ (5, 6)
  static final int MID = 4, PAIR_A = 5, PAIR_B = 6, LIMIT = 15;
  static final int[] FIVE = {0, 1, MID, 2, 3}, SIX = {0, 1, PAIR_A, PAIR_B, 2, 3};  // ปุ่มบนจอ เรียงจากซ้าย
  static final float MOVE = 0.9f;  // เวลาอนิเมชันเปลี่ยนปุ่ม (วินาที)
  final boolean extra;   // เพลงนี้มีปุ่มแทรก
  int midMisses;
  // อีกฝ่ายดันหลอดกลับ (เฉพาะ Shucks Roblox) ปรับความยากได้ที่นี่
  static final float PUSH = 1.5f;       // เลือดที่เสียต่อโน้ตของคู่แข่ง 1 ตัว (มาก = ยาก)
  static final float PUSH_HOLD = 6f;    // เลือดที่เสียต่อวินาทีตอนคู่แข่งลากเสียง
  static final int PUSH_FLOOR = 5;      // ดันได้ต่ำสุดเท่านี้ ไม่ตายจนกว่าจะพลาดเอง
  int oppNext;                          // โน้ตคู่แข่งตัวถัดไป
  float oppUntil, oppFrom, pushed;      // ช่วงลากเสียง เวลาเฟรมก่อน และเลือดที่สะสมรอหัก
  float changedAt = -1;  // เวลาที่เริ่มเปลี่ยนเป็นลูกศรคู่ (-1 = ยัง)
  final Bitmap mid;      // รูปปุ่มกลาง
  final Bitmap[] pairIdle = new Bitmap[2], pairHit = new Bitmap[2];
  final float[] hitAt = new float[7];  // เวลาที่กดโดนล่าสุด
  final int[] under = new int[32];   // ช่องที่แต่ละนิ้วอยู่
  final float dp;
  float end = 240;
  final float[] flash = new float[7];
  final float[] missUntil = new float[7];
  final Note[] holding = new Note[7];  // โน้ตยาวที่กำลังกดค้าง
  final int[] finger = new int[7];     // นิ้วที่กดค้างอยู่ในแต่ละช่อง
  MediaPlayer player;
  float grow;  // หน้าต่างใหญ่ขยายช่วง GF: 0 = ปกติ, 1 = เกือบเต็มจอ
  boolean wallpaperDone;
  Glitch screen;  // กลิตช์ทั้งจอตอนเริ่มเพลง (เฉพาะ SSV3)
  // ช่วงโคลน หน้าต่างลูกศรสลับที่กันทุก 2 จังหวะ
  static final float SWAP = 2 * Stage.BEAT, CLONE_FROM = 182.06f, CLONE_TO = 208.55f;
  static final int[][] ORDERS = {{1, 0, 3, 2}, {3, 2, 1, 0}, {2, 3, 0, 1}, {0, 2, 1, 3}, {3, 1, 2, 0}, {1, 3, 0, 2}};
  static final int[] STRAIGHT = {0, 1, 2, 3};
  final float[] spot = {0, 1, 2, 3};  // ตำแหน่งที่วาดของหน้าต่างแต่ละลูกศร
  Bitmap copy;  // ภาพในหน้าต่างที่เอาไปโคลน
  int adjust;  // ปรับจังหวะ (มิลลิวินาที) ค่าบวก = ลูกศรมาเร็วขึ้น
  boolean playing;
  long began;
  int score, combo, health, pose = -1;
  float poseUntil, sayUntil;
  String say = "";
  boolean over, lost;

  public Game(Context c, int song, Bitmap act, Runnable exit, java.util.function.Consumer<Boolean> turn) {
    super(c);
    stage = song == 0 ? new Stage(c) : null;
    silly = song == 1 ? new Silly(c) : null;
    shucks = song == 2 || song == 6 ? new Shucks(c, song == 6) : null;
    ssv = song == 3 ? new Ssv3(c) : null;
    cawm = song == 4 ? new Cawm(c) : null;
    party = song == 5 ? new NoParty(c) : null;
    folder = song == 0 ? "" : song == 1 ? "silly/" : song == 2 || song == 6 ? "shucks/" : song == 3 ? "ssv3/" : song == 4 ? "cawm/" : "noparty/";
    this.exit = exit;
    extra = song == 6;
    try {
      mid = extra ? Stage.image(c, "shucks/mid.png") : null;
      for (int i = 0; extra && i < 2; i++) {
        pairIdle[i] = Stage.image(c, "shucks/" + (i == 0 ? "a" : "b") + "_idle.png");
        pairHit[i] = Stage.image(c, "shucks/" + (i == 0 ? "a" : "b") + "_hit.png");
      }
    }
    catch (java.io.IOException e) { throw new RuntimeException(e); }
    this.turn = turn;
    adjust = c.getSharedPreferences("game", 0).getInt("adjust", 0);
    dp = getResources().getDisplayMetrics().density;
    try (java.io.BufferedReader in = new java.io.BufferedReader(
        new java.io.InputStreamReader(c.getAssets().open(folder + "chart.txt")))) {
      String line;
      while ((line = in.readLine()) != null) {
        String[] part = line.trim().split(" ");
        if (part.length >= 3) {
          Note n = new Note(LEAD + Integer.parseInt(part[0]) / 1000f, Integer.parseInt(part[1]),
            Integer.parseInt(part[2]) / 1000f);
          if (part.length > 3) n.kind = Integer.parseInt(part[3]);
          n.alt = n.kind == 1;
          notes.add(n);
        }
      }
    } catch (java.io.IOException e) { throw new RuntimeException(e); }
    if (extra) addMiddle();
    for (Note n : notes) n.home = n.lane;
    skin = new Skin(c, ssv != null ? "ssv3/" : shucks != null ? "shucks/" : "");
    pops = new Combo(c, ssv == null ? "ui/" : "ssv3/ui/");
    if (shucks != null) try {
      bars[0] = Stage.image(c, "shucks/bar_black.png");
      bars[1] = Stage.image(c, "shucks/bar_red.png");
      iconShade = Stage.image(c, "shucks/icon_shade.png"); iconMarv = Stage.image(c, "shucks/icon_marv.png");
      iconDetg = Stage.image(c, "shucks/icon_detg.png"); iconDad = Stage.image(c, "shucks/icon_dady.png");
      iconDuet = Stage.image(c, "shucks/icon_duet.png");
    } catch (java.io.IOException e) { throw new RuntimeException(e); }
    start();
  }

  // แบ่งโน้ตเดี่ยวทุกตัวที่ 6 ไปลงปุ่มกลาง จังหวะยังตรงเพลงเหมือนเดิม
  void addMiddle() {
    java.util.Collections.sort(notes, (x, y) -> Float.compare(x.t, y.t));
    int count = 0;
    float busy = 0;  // เวลาที่โน้ตยาวก่อนหน้าจบ
    for (int i = 0; i < notes.size(); i++) {
      Note n = notes.get(i);
      boolean alone = n.t > busy
        && (i == 0 || n.t - notes.get(i - 1).t > 0.06f)
        && (i + 1 == notes.size() || notes.get(i + 1).t - n.t > 0.06f);
      if (alone && ++count % 6 == 0) n.lane = MID;
      if (n.len > 0) busy = Math.max(busy, n.t + n.len);
    }
    // ปุ่มพิเศษ: โน้ตเว้นโน้ตยืดเป็นโน้ตยาว (ไม่เกิน 0.6 วินาที และจบก่อนโน้ตพิเศษตัวถัดไป)
    Note last = null;
    int nth = 0;
    for (Note n : notes) {
      if (n.lane != MID) continue;
      if (last != null) {
        float len = Math.min(0.6f, n.t - last.t - 0.2f);
        if (len >= 0.3f && len > last.len) last.len = len;
      }
      last = ++nth % 2 == 1 ? n : null;
    }
  }

  // ท่าร้องของตัวละครมีแค่ 4 ทิศ ปุ่มกลางใช้ท่าขึ้น
  static int posed(int lane) { return lane == MID ? 2 : lane == PAIR_A ? 3 : lane == PAIR_B ? 0 : lane; }

  // พลาดปุ่มกลางครบ: ปุ่มกลางสไลด์ลง แล้วลูกศรคู่สไลด์ขึ้นมาแทน
  void change(float t) {
    changedAt = t;
    boolean second = false;
    for (Note n : notes) {
      if (n.done || n.lane != MID) continue;
      if (n.t < t + MOVE + TRAVEL) n.done = true;  // โน้ตที่มาระหว่างอนิเมชันข้ามไป ไม่นับพลาด
      else { n.lane = second ? PAIR_B : PAIR_A; second = !second; }
    }
    java.util.Arrays.fill(under, -1);
  }

  // คู่แข่งร้องตามจังหวะใน opp.txt แล้วดันหลอดกลับ (song = เวลาในเพลง)
  void push(float song) {
    float held = Math.max(0, Math.min(song, oppUntil) - oppFrom);
    pushed += held * PUSH_HOLD;
    oppFrom = Math.max(oppFrom, song);
    while (oppNext < shucks.notes.size()) {
      String[] n = shucks.notes.get(oppNext);
      float at = Shucks.number(n[0]) / 1000f, len = Shucks.number(n[2]) / 1000f;
      if (at > song) break;
      pushed += PUSH;
      if (len > 0) oppUntil = Math.max(oppUntil, at + len);
      oppNext++;
    }
    int lose = (int) pushed;
    pushed -= lose;
    if (health > PUSH_FLOOR) health = Math.max(PUSH_FLOOR, health - lose);
  }

  // ปุ่มที่กดได้ตอนนี้ เรียงจากซ้าย
  int[] row() { return changedAt < 0 ? FIVE : SIX; }

  // ปุ่มที่ต้องวาด (ระหว่างเปลี่ยน ปุ่มกลางยังอยู่จนกว่าจะสไลด์ลงพ้นจอ)
  int[] drawn(float t) {
    if (!extra) return new int[] {0, 1, 2, 3};
    if (changedAt < 0) return FIVE;
    return t - changedAt < MOVE ? new int[] {0, 1, 2, 3, MID, PAIR_A, PAIR_B} : SIX;
  }

  // ---------- เสียง ----------
  void start() {
    stop();
    for (Note n : notes) { n.done = false; n.lane = n.home; }
    midMisses = 0; changedAt = -1;
    oppNext = 0; oppUntil = 0; oppFrom = 0; pushed = 0;
    for (int i = 0; i < 7; i++) { flash[i] = 0; missUntil[i] = 0; holding[i] = null; finger[i] = -1; hitAt[i] = -1; }
    java.util.Arrays.fill(under, -1);
    if (stage != null) stage.reset(); else if (silly != null) silly.reset(); else if (ssv != null) ssv.reset(); else if (cawm != null) cawm.reset();
    pops.reset();
    motion.reset(); alt = false; move.reset(); missed = false; grow = 0; wallpaperDone = false;
    if (screen != null) screen.hide();
    for (int i = 0; i < 4; i++) spot[i] = i;
    score = 0; combo = 0; health = 50; shownHealth = 50; pose = -1;
    poseStart = 0; poseUntil = 0; sayUntil = 0; over = false; lost = false;
    try {
      player = new MediaPlayer();
      try (android.content.res.AssetFileDescriptor f = getContext().getAssets().openFd(stage != null ? "paranoia.ogg" : folder + "song.ogg")) {
        player.setDataSource(f.getFileDescriptor(), f.getStartOffset(), f.getLength());
      }
      player.prepare();
      end = LEAD + player.getDuration() / 1000f;
      if (ssv != null) end = Math.min(end, LEAD + Ssv3.LAST);  // ตัดช่วงเครดิตท้ายเพลง
    } catch (Exception e) {
      stop();
      android.widget.Toast.makeText(getContext(), "เปิดเพลงไม่ได้", android.widget.Toast.LENGTH_SHORT).show();
    }
    began = SystemClock.uptimeMillis();
    invalidate();
  }

  public void stop() {
    if (screen != null) screen.hide();
    playing = false;
    if (player != null) {
      player.release();
      player = null;
    }
  }

  float now() { return clock() + adjust / 1000f; }

  void shift(int ms) {
    adjust = Math.max(-500, Math.min(500, adjust + ms));
    getContext().getSharedPreferences("game", 0).edit().putInt("adjust", adjust).apply();
    invalidate();
  }

  // เวลาตามตำแหน่งเพลงจริง
  float clock() {
    float t = (SystemClock.uptimeMillis() - began) / 1000f;
    if (player == null) return t;
    if (!playing) {
      if (t >= LEAD) { player.start(); playing = true; }
      return t;
    }
    float at = player.getCurrentPosition() / 1000f;
    if (at > 0.2f && player.isPlaying() && Math.abs(at + LEAD - t) > 0.05f) {
      began -= (long) ((at + LEAD - t) * 1000);
      t = at + LEAD;
    }
    return t;
  }

  // ---------- ตำแหน่งหน้าต่าง ----------
  boolean wide() { return getWidth() > getHeight(); }

  // จุดกึ่งกลางลูกศรตอนแนวนอน (สัดส่วนของความกว้าง) สองคู่เข้ามาใกล้กลางจอแบบ FNF มือถือ
  static final float[] CENTER = {0.266f, 0.386f, 0.59f, 0.71f};
  static final float[] CENTER5 = {0.22f, 0.34f, 0.5f, 0.66f, 0.78f};
  static final float[] CENTER6 = {0.17f, 0.29f, 0.42f, 0.58f, 0.71f, 0.83f};

  // ความกว้างของช่องลูกศรหนึ่งช่อง
  int columns() { return !extra ? 4 : row().length; }
  float cell(int n) {
    return wide() ? Math.min(getHeight() * 0.22f, getWidth() * 0.115f) : getWidth() / (float) n;
  }
  float cell() { return cell(columns()); }

  // ขอบซ้ายของช่องที่ k เมื่อมีทั้งหมด n ช่อง
  float slot(int k, int n) {
    float[] at = n == 6 ? CENTER6 : n == 5 ? CENTER5 : CENTER;
    return wide() ? at[k] * getWidth() - cell(n) / 2 : k * cell(n);
  }
  float slot(int k) { return slot(k, columns()); }

  static int find(int[] list, int lane) {
    for (int i = 0; i < list.length; i++) if (list[i] == lane) return i;
    return -1;
  }

  // ขอบบนของหน้าต่างลูกศรตอนนิ่ง
  float arrowTop() {
    return getHeight() - Math.min(cell() - 6 * dp, 92 * dp) - (wide() ? 28 : 48) * dp;
  }

  // หน้าต่างใหญ่: แนวตั้งอยู่ด้านบน แนวนอนอยู่ตรงกลาง
  RectF big() {
    float w = getWidth(), h = getHeight();
    if (wide()) {
      // เล็กพอให้มีที่ลอยไปมาได้ทั้งจอ และไม่บังลูกศร
      float wh = arrowTop() - 12 * dp, ww = (wh - 37 * dp) * (ssv == null && cawm == null && party == null ? 960f / 638 : 16f / 9);
      float x = (w - ww) / 2, y = 6 * dp;
      // ตอนขยาย: เต็มจอ ลูกศรวาดทับด้านล่าง
      return new RectF(x * (1 - grow), y * (1 - grow), x + ww + (w - x - ww) * grow, y + wh + (h - y - wh) * grow);
    }
    float ww = w * (ssv == null ? 0.96f : 0.99f), wh = ssv == null && cawm == null && party == null ? h * 0.46f : (ww - 6 * dp) * 9 / 16 + 37 * dp, x = (w - ww) / 2, y = 24 * dp;
    // ตอนขยาย: กว้างเต็มจอ ยาวลงมาถึงเหนือหน้าต่างลูกศร
    float low = h - Math.min(w / 4 - 6 * dp, 92 * dp) - 56 * dp;
    return new RectF(x * (1 - grow), y * (1 - grow), x + ww + (w - x - ww) * grow, y + wh + (low - y - wh) * grow);
  }

  // ขยายตอน step 1008 (1.5 วินาที) หดกลับตอน step 1296 (0.5 วินาที) ตาม Window.lua
  static float growth(float song) {
    float up = Math.max(0, Math.min(1, (song - 1008 * Stage.STEP) / 1.5f));
    float down = Math.max(0, Math.min(1, (song - Stage.HEAD) / 0.5f));
    return up * up * (1 - down) * (1 - down);
  }

  // เปลี่ยนวอลเปเปอร์หน้าโฮม: Paranoia หลังจบช่วง GF, SSV3 ตอนเริ่มเพลง (ทำในเธรดแยก เกมจะได้ไม่สะดุด)
  void wallpaper() {
    wallpaperDone = true;
    final Context c = getContext().getApplicationContext();
    new Thread(() -> {
      try (java.io.InputStream in = c.getAssets().open(folder + "wallpaper.jpg")) {
        android.app.WallpaperManager.getInstance(c).setStream(in, null, false, android.app.WallpaperManager.FLAG_SYSTEM);
      } catch (Exception e) {
        post(() -> android.widget.Toast.makeText(c, "เปลี่ยนวอลเปเปอร์ไม่ได้", android.widget.Toast.LENGTH_SHORT).show());
      }
    }).start();
  }

  // ช่องที่ลูกศรแต่ละอันอยู่ ในรอบที่ k
  static int[] order(int k) {
    float at = k * SWAP;
    return at >= CLONE_FROM && at < CLONE_TO ? ORDERS[k % ORDERS.length] : STRAIGHT;
  }

  void swap(float song) {
    int k = (int) Math.floor(song / SWAP);
    int[] from = order(k - 1), to = order(k);
    float q = Math.min(1, (song - k * SWAP) / 0.14f);
    q = q * q * (3 - 2 * q);
    for (int i = 0; i < 4; i++) spot[i] = over || k < 1 ? i : from[i] + (to[i] - from[i]) * q;
  }

  // โคลนหน้าต่างเป็นตาราง n x n เต็มจอจริง เว้นช่องให้เห็นหน้าจอโทรศัพท์
  void clones(Canvas c, int n, float song, int pose, float held) {
    float w = getWidth();
    float h = wide() ? getHeight() : getHeight() - Math.min(w / 4 - 6 * dp, 92 * dp) - 56 * dp;
    float cw = w / n, ch = h / n, bar = ch * 0.09f, edge = Math.max(1, cw * 0.012f), gap = cw * 0.03f;
    int pw = wide() ? 640 : 360, ph = Math.max(1, Math.round(pw * h / w));
    if (copy == null || copy.getWidth() != pw || copy.getHeight() != ph) copy = Bitmap.createBitmap(pw, ph, Bitmap.Config.ARGB_8888);
    stage.draw(new Canvas(copy), new RectF(0, 0, pw, ph), song, pose, held, missed);
    Rect all = new Rect(0, 0, pw, ph);
    RectF to = new RectF();
    for (int row = 0; row < n; row++)
      for (int col = 0; col < n; col++) {
        float l = col * cw + gap, t = row * ch + gap, r = (col + 1) * cw - gap, b = (row + 1) * ch - gap;
        paint.setColor(0xff0055e5);
        c.drawRect(l, t, r, b, paint);
        paint.setColor(0xffdc5032);
        c.drawRect(r - edge - bar * 0.7f, t + bar * 0.15f, r - edge, t + bar * 0.85f, paint);
        paint.setColor(0xffffffff);
        to.left = l + edge; to.top = t + bar; to.right = r - edge; to.bottom = b - edge;
        c.drawBitmap(copy, all, to, paint);
      }
  }

  // ย้าย หมุน ย่อหน้าต่างใหญ่ตามสคริปต์ของเพลง
  void place(float song) {
    move.reset();
    if (over) return;
    if (stage != null) motion.update(song); else if (silly != null) silly.window(song, motion); else if (shucks != null) Shucks.window(song, motion); else motion.reset();
    RectF b = big();
    float size = motion.size, w = getWidth();
    // ขอบล่างคิดจากตำแหน่งนิ่งของหน้าต่างลูกศร ห้ามใช้ small() เพราะมีเอฟเฟกต์ตอนกดปนอยู่
    float arrows = getHeight() - Math.min(w / 4 - 6 * dp, 92 * dp) - 48 * dp;
    float low = wide() ? arrowTop() : arrows - 24 * dp, high = wide() ? 6 * dp : 10 * dp;
    float away = Math.min(1, (1 - size) / (1 - Motion.SMALL));
    float x = w / 2 + motion.u * Math.max(0, w - b.width() * size) / 2;
    float roamY = (high + low) / 2 + motion.v * Math.max(0, low - high - b.height() * size) / 2;
    float y = b.centerY() + (roamY - b.centerY()) * away;
    // สั่นทั้งหน้าต่างตอนฉากสั่น
    float power = (stage != null ? Stage.shake(song) : silly != null ? silly.shaking : 0) * w;
    if (screen != null && screen.running()) power = 0.025f * w;
    x += (float) Math.sin(song * 83) * power;
    y += (float) Math.cos(song * 101) * power;
    move.postTranslate(-b.centerX(), -b.centerY());
    move.postScale(size, size);
    move.postRotate(motion.angle);
    move.postTranslate(x, y);
  }

  // หน้าต่างลูกศรเล็ก 4 อันด้านล่าง ลอยขยับเล็กน้อย
  RectF small(int i, float t) {
    float h = getHeight(), lane = cell();
    float ww = lane - 6 * dp, wh = Math.min(ww, 92 * dp);
    float[] step = {0, 9, 14, 3, 6, 11, 5};
    float x, down = 0;
    if (extra) {
      float since = changedAt < 0 ? 0 : now() - changedAt;
      float q = Math.max(0, Math.min(1, since / 0.5f));
      q = q * q * (3 - 2 * q);
      int old = find(FIVE, i), next = find(SIX, i);
      if (old >= 0 && next >= 0) {  // ปุ่มเดิม: เลื่อนกลับเข้าที่
        x = slot(old, 5) + (slot(next, 6) - slot(old, 5)) * q;
        ww = cell(5) + (cell(6) - cell(5)) * q - 6 * dp;
      } else if (old >= 0) {  // ปุ่มกลาง: สไลด์ลงหายไป
        x = slot(old, 5);
        ww = cell(5) - 6 * dp;
        float k = Math.max(0, Math.min(1, since / 0.45f));
        down = k * k * 220 * dp;
      } else {  // ลูกศรคู่: สไลด์ขึ้นมา เด้งเกินนิดนึง
        x = slot(next, 6);
        ww = cell(6) - 6 * dp;
        float k = Math.max(0, Math.min(1, (since - 0.35f) / (MOVE - 0.35f))) - 1;
        down = -(k * k * (2.7f * k + 1.7f)) * 220 * dp;
      }
      wh = Math.min(ww, 92 * dp);
      x += 3 * dp;
    } else {
      int from = (int) spot[i], to = Math.min(3, from + 1);
      x = slot(from) + (slot(to) - slot(from)) * (spot[i] - from) + 3 * dp;
    }
    x += (float) Math.sin(t * 2.1f + i * 1.3f) * 2.5f * dp;
    float y = h - wh - (wide() ? 28 : 48) * dp + step[i] * dp + (float) Math.sin(t * 3f + i * 1.7f) * 4 * dp + down;
    float pop = Math.max(0, flash[i] - t) / 0.15f * 5 * dp;
    if (ssv != null && now() - LEAD < ssv.glitch + 0.05f) { x += ssv.jitterX; y += ssv.jitterY; }
    float shake = t < missUntil[i] ? (float) Math.sin(t * 70) * 5 * dp : 0;
    return new RectF(x - pop + shake, y - pop, x + ww + pop + shake, y + wh + pop);
  }

  // ---------- การกด ----------
  public boolean onTouchEvent(MotionEvent e) {
    int a = e.getActionMasked();
    if (a == MotionEvent.ACTION_UP || a == MotionEvent.ACTION_POINTER_UP) {
      release(e.getPointerId(e.getActionIndex()));
      return true;
    }
    if (a == MotionEvent.ACTION_CANCEL) {
      for (int k = 0; k < 7; k++) release(finger[k]);
      return true;
    }
    if (a == MotionEvent.ACTION_MOVE) {
      // ลากนิ้วข้ามช่องก็กดได้ ใช้เก็บโน้ตคู่ด้วยนิ้วเดียว
      if (over) return true;
      for (int i = 0; i < e.getPointerCount(); i++) slide(e.getPointerId(i), e.getX(i), e.getY(i));
      return true;
    }
    if (a != MotionEvent.ACTION_DOWN && a != MotionEvent.ACTION_POINTER_DOWN) return true;
    int i = e.getActionIndex();
    float x = e.getX(i), y = e.getY(i), w = getWidth(), h = getHeight();
    RectF b = big();
    // แปลงจุดที่แตะกลับเป็นตำแหน่งในหน้าต่างใหญ่ที่ขยับอยู่
    float[] in = {x, y};
    if (move.invert(undo)) undo.mapPoints(in);
    float bx = in[0], by = in[1];
    boolean onBar = by >= b.top && by < b.top + 40 * dp;
    if (onBar && bx > spot(b, 0) - 17 * dp && bx <= b.right) {
      stop(); exit.run(); return true;
    }
    if (over) {
      if (dying()) return true;
      if (x > b.left && x < b.right) {
        if (Math.abs(y - (b.bottom - 92 * dp)) < 26 * dp) start();
        else if (Math.abs(y - (b.bottom - 36 * dp)) < 26 * dp) { stop(); exit.run(); }
      }
      return true;
    }
    if (onBar) {
      if (Math.abs(bx - spot(b, 1)) <= 17 * dp) { turn.accept(!wide()); start(); return true; }
      if (Math.abs(bx - spot(b, 2)) <= 17 * dp) { shift(25); return true; }
      if (Math.abs(bx - spot(b, 3)) <= 17 * dp) { shift(-25); return true; }
    }
    if (ssv != null && bx > b.left && bx < b.right && by < b.bottom && by > b.top + 40 * dp) {
      float[] at = ssv.point(new RectF(b.left + 3 * dp, b.top + 34 * dp, b.right - 3 * dp, b.bottom - 3 * dp), bx, by);
      ssv.tap(at[0], at[1], now() - LEAD);
      return true;
    }
    under[e.getPointerId(i) & 31] = -1;
    slide(e.getPointerId(i), x, y);
    return true;
  }

  // จุดกึ่งกลางปุ่มบนแถบหัว นับจากขวา: 0 = ปิด, 1 = หมุนจอ, 2 = เร็วขึ้น, 3 = ช้าลง
  float spot(RectF b, int k) { return b.right - 16 * dp - k * 34 * dp; }

  // ปุ่มสัญลักษณ์บนแถบหัวหน้าต่างใหญ่
  void tools(Canvas c, RectF b) {
    float y = b.top + 17 * dp, s = 12 * dp;
    for (int k = 0; k < 4; k++) {
      float x = spot(b, k);
      box(c, x - s, y - s, x + s, y + s, 4 * dp, k == 0 ? 0xffdc5032 : 0xff3c82fa);
      if (k == 0) text(c, "X", x, y + 6 * dp, 16, 0xffffffff);
    }
    paint.setColor(0xffffffff);
    // หมุนจอ: รูปมือถือในแนวที่จะสลับไป
    float x = spot(b, 1), w = wide() ? 5 * dp : 8 * dp, h = wide() ? 8 * dp : 5 * dp;
    box(c, x - w, y - h, x + w, y + h, 2 * dp, 0xffffffff);
    box(c, x - w + 2 * dp, y - h + 2 * dp, x + w - 2 * dp, y + h - 2 * dp, dp, 0xff3c82fa);
    paint.setColor(0xffffffff);
    for (int k = 2; k <= 3; k++) {
      x = spot(b, k);
      c.drawRect(x - 7 * dp, y - 1.5f * dp, x + 7 * dp, y + 1.5f * dp, paint);
      if (k == 2) c.drawRect(x - 1.5f * dp, y - 7 * dp, x + 1.5f * dp, y + 7 * dp, paint);
    }
    text(c, "" + adjust, spot(b, 3) - 34 * dp, y + 4 * dp, 12, 0xffffffff);
  }

  // รอยต่อระหว่างช่อง k-1 กับ k
  float edge(int k) { return (slot(k - 1) + slot(k) + cell()) / 2; }

  void slide(int id, float x, float y) {
    if (y < getHeight() * (wide() ? 0.45f : 0.6f)) { under[id & 31] = -1; return; }
    // นับเป็นลูกศรอันที่อยู่ใกล้นิ้วที่สุด
    int lane = 0;
    while (lane < columns() - 1 && x >= edge(lane + 1)) lane++;
    int was = under[id & 31];
    if (lane == was) return;
    // ต้องเข้าช่องใหม่ลึกพอ กันนิ้วสั่นตรงรอยต่อ
    if (was >= 0 && Math.abs(lane - was) == 1 && Math.abs(x - edge(Math.max(lane, was))) < 6 * dp) return;
    under[id & 31] = lane;
    // ช่องที่แตะ อาจเป็นลูกศรอื่นถ้ากำลังสลับที่กัน
    if (extra) { press(row()[lane], id); return; }
    int[] now = order((int) Math.floor((now() - LEAD) / SWAP));
    for (int i = 0; i < 4; i++)
      if (now[i] == lane) { press(i, id); break; }
  }

  void press(int lane, int id) {
    float t = now();
    flash[lane] = t + 0.15f;
    Note best = null;
    for (Note n : notes)
      if (!n.done && n.lane == lane && Math.abs(n.t - t) <= 0.18f
          && (best == null || Math.abs(n.t - t) < Math.abs(best.t - t))) best = n;
    if (best != null) {
      best.done = true;
      alt = best.alt;
      if (ssv != null) ssv.hit(lane, best.kind, best.len, t - LEAD);
      float d = Math.abs(best.t - t);
      int rank = Combo.rank(d);
      score += Combo.SCORE[rank];
      sayUntil = 0;
      combo++;
      pops.hit(rank, combo, t);
      health = Math.min(100, health + 3);
      pose = posed(lane);
      poseStart = t;
      missed = false;
      hitAt[lane] = t;
      if (best.len > 0) { holding[lane] = best; finger[lane] = id; }
      poseUntil = t + 0.35f;
    }
    invalidate();
  }

  // ยกนิ้วก่อนโน้ตยาวจบ = หลุด
  void release(int id) {
    for (int k = 0; k < 7; k++) {
      if (id < 0 || finger[k] != id) continue;
      finger[k] = -1;
      Note n = holding[k];
      holding[k] = null;
      float t = now();
      if (n != null && t < n.t + n.len - 0.12f) {
        if (ssv != null) ssv.letGo(k);
        combo = 0;
        health -= 3;
        missUntil[k] = (SystemClock.uptimeMillis() - began) / 1000f + 0.25f;
        say("หลุด", t);
      }
    }
  }

  void say(String s, float t) { say = s; sayUntil = t + 0.5f; }

  // ---------- วาด ----------
  void box(Canvas c, float l, float t, float r, float b, float round, int color) {
    paint.setColor(color);
    c.drawRoundRect(new RectF(l, t, r, b), round, round, paint);
  }

  void text(Canvas c, String s, float x, float y, float size, int color) {
    paint.setColor(color);
    paint.setTextAlign(Paint.Align.CENTER);
    paint.setTextSize(size * dp);
    paint.setFakeBoldText(true);
    c.drawText(s, x, y, paint);
  }

  // วงรอบโน้ตพิเศษ: ดาบสีแดง กระสุนสีเหลือง
  void mark(Canvas c, int kind, float x, float y, float size) {
    paint.setColor(kind == Ssv3.SWORD ? 0xd0ff1030 : 0xd0ffc400);
    c.drawCircle(x, y, size * 0.62f, paint);
  }

  // ให้ดูฉากตายของเพลงที่สามก่อน แล้วค่อยขึ้นปุ่ม
  boolean dying() { return ssv != null && lost && (SystemClock.uptimeMillis() - began) / 1000f - lostAt < 2.5f; }

  // หน้าต่างสไตล์ Form1
  void window(Canvas c, RectF r, float bar) {
    box(c, r.left, r.top, r.right, r.bottom, 6 * dp, 0xff0055e5);
    paint.setColor(0xffffffff);
    c.drawRect(r.left + 3 * dp, r.top + bar, r.right - 3 * dp, r.bottom - 3 * dp, paint);
    float s = bar * 0.62f, y = r.top + (bar - s) / 2, x = r.right - 4 * dp - s;
    box(c, x, y, x + s, y + s, 3 * dp, 0xffdc5032);
    text(c, "X", x + s / 2, y + s * 0.78f, s * 0.7f / dp, 0xffffffff);
    for (int i = 0; i < (bar > 30 * dp ? 0 : r.width() < 84 * dp ? 1 : 2); i++) {  // หน้าต่างใหญ่ใช้ที่ตรงนี้วางปุ่มจริง (tools)
      x -= s + 2 * dp;
      box(c, x, y, x + s, y + s, 3 * dp, 0xff3c82fa);
    }
    text(c, bar > 30 * dp ? "Form1 v61" : "Form1", r.left + bar * (bar > 30 * dp ? 1.6f : 0.95f), r.top + bar * 0.68f, bar * 0.42f / dp, 0xffffffff);
  }

  protected void onDetachedFromWindow() {
    if (screen != null) screen.hide();
    if (ssv != null) ssv.release();
    if (cawm != null) cawm.release();
    super.onDetachedFromWindow();
  }

  // ---------- ภาพแอปด้านหลังที่บิดตลอดเพลง (เฉพาะ SSV3) ----------
  static final int COLS = 12, ROWS = 24;
  final float[] mesh = new float[(COLS + 1) * (ROWS + 1) * 2];
  final Paint ghost = new Paint(Paint.FILTER_BITMAP_FLAG);
  final java.util.Random noise = new java.util.Random();
  final int[] where = new int[2];

  void behind(Canvas c, Bitmap picture, float clock, boolean hard) {
    float w = getWidth(), h = getHeight(), power = hard ? 2.5f : 1;
    getLocationOnScreen(where);
    // ขยายภาพให้เต็มจอโดยไม่ยืดเพี้ยน (เผื่อเล่นแนวนอน) และเผื่อขอบไว้ตอนบิด
    float k = Math.max((w + where[0]) / picture.getWidth(), (h + where[1]) / picture.getHeight()) * 1.12f;
    float pw = picture.getWidth() * k, ph = picture.getHeight() * k;
    float left = (w - where[0] - pw) / 2, top = (h - where[1] - ph) / 2;
    noise.setSeed((long) (clock * 9));
    int i = 0;
    float tear = 0;
    for (int row = 0; row <= ROWS; row++) {
      if (row % 2 == 0) tear = noise.nextInt(9) == 0 ? (noise.nextFloat() - 0.5f) * w * 0.14f : 0;
      for (int col = 0; col <= COLS; col++) {
        mesh[i++] = left + pw * col / COLS + power * (tear + (float) Math.sin(row * 0.5f + clock * 4) * w * 0.022f);
        mesh[i++] = top + ph * row / ROWS + power * (float) Math.sin(col * 0.8f + clock * 3) * h * 0.007f;
      }
    }
    c.drawColor(0xff000000);
    c.drawBitmapMesh(picture, COLS, ROWS, mesh, 0, null, 0, ghost(0xffffffff, 255));
    float shift = power * w * 0.014f * (1 + (float) Math.sin(clock * 7));
    c.save();
    c.translate(-shift, 0);
    c.drawBitmapMesh(picture, COLS, ROWS, mesh, 0, null, 0, ghost(0xffff0044, 80));
    c.translate(shift * 2, 0);
    c.drawBitmapMesh(picture, COLS, ROWS, mesh, 0, null, 0, ghost(0xff00eeff, 80));
    c.restore();
    c.drawColor(0x55000000);  // หรี่ลงนิดนึง ลูกศรจะได้มองชัด
  }

  Paint ghost(int color, int alpha) {
    ghost.setColorFilter(color == 0xffffffff ? null : new PorterDuffColorFilter(color, PorterDuff.Mode.MULTIPLY));
    ghost.setAlpha(alpha);
    return ghost;
  }

  // รูปปุ่มกลาง กว้างเท่า size
  void middle(Canvas c, float x, float y, float size) {
    float half = size / 2, tall = half * mid.getHeight() / mid.getWidth();
    paint.setColor(0xffffffff);
    c.drawBitmap(mid, null, new RectF(x - half, y - tall, x + half, y + tall), paint);
  }

  // ลูกศรคู่ กว้างเท่า size (ภาพตอนกดโดนมีแสงรอบ จึงวาดใหญ่กว่าตัวลูกศร)
  void pair(Canvas c, int lane, boolean good, float x, float y, float size) {
    Bitmap b = (good ? pairHit : pairIdle)[lane - PAIR_A];
    float half = size / 2 * (good ? 260f / 148 : 1), tall = half * b.getHeight() / b.getWidth();
    paint.setColor(0xffffffff);
    c.drawBitmap(b, null, new RectF(x - half, y - tall, x + half, y + tall), paint);
  }

  // หลอดเลือดแบบ FNF: ฝั่งซ้ายแดง = คู่แข่ง ฝั่งขวาเขียว = เรา หน้าตัวละครอยู่ตรงจุดแบ่ง คืนค่าตำแหน่งบรรทัดคะแนน
  float shuckBar(Canvas c, RectF b, float song) {
    int k = song < Shucks.LIT ? 0 : 1;
    float left = b.left + 6 * dp, width = b.width() - 12 * dp, u = width / 1068, top = b.top + 40 * dp;
    RectF to = new RectF(left, top, left + width, top + 125 * u);
    shownHealth += (Math.max(0, Math.min(100, health)) - shownHealth) * 0.2f;
    float from = left + 135 * u, end = left + 935 * u, split = end - (end - from) * shownHealth / 100;
    // กรอบมีร่องใสตรงกลาง ทาสีเลือดไว้ข้างใต้แล้ววางกรอบทับ
    paint.setColor(0xffe02030);
    c.drawRect(from, top + 47 * u, split, top + 58 * u, paint);
    paint.setColor(0xff30e050);
    c.drawRect(split, top + 47 * u, end, top + 58 * u, paint);
    paint.setColor(0xffffffff);
    c.drawBitmap(bars[k], null, to, paint);
    // หน้าที่ใช้ตามช่วงเพลง: ช่วง Rose ร้องด้วย (2:25-3:05) ใช้หน้าคู่
    Bitmap foe = k == 0 ? iconShade : iconDetg;
    Bitmap me = k == 0 ? iconMarv : song >= 145.2f && song < 184.55f ? iconDuet : iconDad;
    float size = 125 * u * 1.45f, y = top + 53 * u;
    face(c, foe, shownHealth > 80, split - size * 0.4f, y, size, false);
    face(c, me, shownHealth < 20, split + size * 0.4f, y, size, true);
    return to.bottom + 16 * dp;
  }

  // ไอคอนมีสองรูปต่อกัน: ซ้ายปกติ ขวาตอนใกล้แพ้
  void face(Canvas c, Bitmap icon, boolean losing, float x, float y, float size, boolean flip) {
    int w = icon.getWidth() / 2;
    Rect from = new Rect(losing ? w : 0, 0, losing ? w * 2 : w, icon.getHeight());
    c.save();
    if (flip) c.scale(-1, 1, x, y);
    paint.setColor(0xffffffff);
    c.drawBitmap(icon, from, new RectF(x - size / 2, y - size / 2, x + size / 2, y + size / 2), paint);
    c.restore();
  }

  protected void onDraw(Canvas c) {
    // ไม่ทาพื้นหลัง จึงเห็นหน้าจอโทรศัพท์ด้านหลัง (ยกเว้น SSV3 ที่วาดภาพบิดแทน)
    float t = over ? end : now();
    float clock = (SystemClock.uptimeMillis() - began) / 1000f;
    float song = t - LEAD;
    if (ssv != null && Shot.behind != null) behind(c, Shot.behind, clock, !over && song < ssv.glitch);
    grow = over ? 0 : stage != null ? growth(song) : silly != null ? Silly.growth(song) : shucks != null ? Shucks.growth(song) : 0;
    if (ssv != null && !over && !wallpaperDone && song >= 0) {
      if (Shot.papered) wallpaperDone = true; else wallpaper();
      if (screen == null) screen = new Glitch(getContext());
      screen.show();
    }
    if (stage != null) {
      if (!over && !wallpaperDone && song >= Stage.HEAD) wallpaper();
      swap(song);
    }
    RectF b = big();
    float cx = b.centerX(), bh = b.height();
    place(song);
    c.save();
    c.concat(move);
    boolean posing = !over && pose >= 0 && t < poseUntil;
    int copies = over || stage == null ? 1 : stage.splitAt(song);
    if (copies > 1) clones(c, copies, song, posing ? pose : -1, t - poseStart);
    else {
      window(c, b, 34 * dp);
      RectF scene = new RectF(b.left + 3 * dp, b.top + 34 * dp, b.right - 3 * dp, b.bottom - 3 * dp);
      if (stage != null) stage.draw(c, scene, over ? 0 : song, posing ? pose : -1, t - poseStart, missed);
      else if (ssv != null) {
        if (over && lost) ssv.death(c, scene, clock - lostAt);
        else ssv.draw(c, scene, over ? Ssv3.LAST : song);
      }
      else if (shucks != null) shucks.draw(c, scene, over ? 20 : song, posing ? pose : -1, t - poseStart, missed);
      else if (cawm != null) cawm.draw(c, scene, over ? 20 : song, posing ? pose : -1, t - poseStart, missed);
      else if (party != null) party.draw(c, scene, over ? 20 : song, posing ? pose : -1, t - poseStart, missed);
      else silly.draw(c, scene, over ? 20 : song, posing ? pose : -1, t - poseStart, alt, missed);
    }
    float textY = b.top + 72 * dp;
    if (shucks != null) textY = shuckBar(c, b, over ? 20 : song);
    else {
      paint.setColor(0xffd94155);
      c.drawRect(b.left + 14 * dp, b.top + 44 * dp, b.right - 14 * dp, b.top + 52 * dp, paint);
      paint.setColor(0xff3cc450);
      c.drawRect(b.left + 14 * dp, b.top + 44 * dp,
        b.left + 14 * dp + (b.width() - 28 * dp) * Math.max(0, health) / 100f, b.top + 52 * dp, paint);
    }
    paint.setShadowLayer(3 * dp, 0, dp, 0xff000000);
    text(c, "คะแนน " + score + "   คอมโบ " + combo, cx, textY, 15, 0xffffffff);
    if (!over) {
      RectF area = new RectF(b.left, b.top + 34 * dp, b.right, b.bottom);
      pops.draw(c, area, t);
      if (t < LEAD && ssv == null) pops.countdown(c, area, t, BEAT);
      if (t < sayUntil) text(c, say, cx, textY + 28 * dp, 24, 0xffffe066);
      String line = stage == null ? null : song >= 963 * Stage.STEP && song < 989 * Stage.STEP ? "What's the Matter Boy?"
        : song >= 989 * Stage.STEP && song < Stage.BLACK ? "Don't you recognise your own girlfriend?" : null;
      if (line != null) text(c, line, cx, b.top + bh * 0.3f, 16, 0xffff4040);
    }
    paint.clearShadowLayer();
    if (!over) tools(c, b);
    c.restore();
    // Silly Billy มีช่วงที่ลูกศรจางหายไป
    float shown = silly != null ? silly.hud : cawm != null ? Cawm.hud(song) : 1;  // Come Along With Me ก็ซ่อนลูกศรบางช่วง
    int fade = over ? 255 : (int) (255 * Math.max(0, Math.min(1, shown)));
    if (fade < 255) c.saveLayerAlpha(0, 0, getWidth(), getHeight(), fade);
    float[] ty = new float[7];
    for (int i : drawn(t)) {
      RectF r = small(i, clock);
      window(c, r, 20 * dp);
      ty[i] = (r.top + 20 * dp + r.bottom) / 2;
      float size = Math.min(r.width(), r.height() - 20 * dp) * 0.8f;
      if (i == MID) {  // ปุ่มกลางใช้รูปของตัวเอง: กดแล้วยุบ กดโดนแล้วขยาย
        float k = !over && (holding[i] != null || (hitAt[i] >= 0 && t - hitAt[i] < 0.17f)) ? 1.18f : !over && t < flash[i] ? 0.85f : 1;
        middle(c, r.centerX(), ty[i], size * k);
      }
      else if (i == PAIR_A || i == PAIR_B) {
        boolean good = !over && (holding[i] != null || (hitAt[i] >= 0 && t - hitAt[i] < 0.17f));
        pair(c, i, good, r.centerX(), ty[i], !over && !good && t < flash[i] ? size * 0.85f : size);
      }
      else if (!over && (holding[i] != null || (hitAt[i] >= 0 && t - hitAt[i] < 0.17f)))
        skin.draw(c, "confirm" + i, holding[i] != null ? (int) (t * 24) % 3 : (int) ((t - hitAt[i]) * 24), r.centerX(), ty[i], size);
      else if (!over && t < flash[i])
        skin.draw(c, "press" + i, (int) ((t - flash[i] + 0.15f) * 24), r.centerX(), ty[i], size);
      else
        skin.draw(c, "idle" + i, 0, r.centerX(), ty[i], size);
    }
    if (!over) {
      // หางโน้ตยาว
      for (Note n : notes) {
        boolean held = holding[n.lane] == n;
        if (n.len <= 0 || (n.done && !held) || n.t - t > TRAVEL) continue;
        RectF r = small(n.lane, clock);
        float speed = ty[n.lane] / TRAVEL;
        float head = held ? ty[n.lane] : ty[n.lane] - (n.t - t) * speed;
        float tail = Math.max(0, ty[n.lane] - (n.t + n.len - t) * speed);
        if (head > tail)
          skin.tail(c, n.lane, r.centerX(), tail, head, Math.min(r.width() * 0.75f, 64 * dp));
      }
      // กดค้างจนครบ
      for (int k = 0; k < 7; k++) {
        Note n = holding[k];
        if (n == null) continue;
        flash[k] = t + 0.05f;
        pose = posed(k);
        poseUntil = t + 0.1f;
        if (t >= n.t + n.len) {
          holding[k] = null;
          finger[k] = -1;
          score += (int) (n.len * 500);
          health = Math.min(100, health + 3);
        }
      }
      for (Note n : notes) {
        if (n.done) continue;
        if (t - n.t > 0.18f) {
          n.done = true;
          combo = 0;
          health -= 4;
          missUntil[n.lane] = clock + 0.25f;
          say("พลาด", t);
          pose = posed(n.lane);
          poseStart = t;
          poseUntil = t + 0.4f;
          missed = true;
          if (n.lane == MID && ++midMisses == LIMIT) change(t);
          if (ssv != null) {
            String warning = ssv.miss(n.lane, n.kind, t - LEAD);
            if (warning != null) say(warning, t);
          }
          continue;
        }
        if (n.t - t > TRAVEL) continue;
        RectF r = small(n.lane, clock);
        float y = ty[n.lane] - (n.t - t) / TRAVEL * ty[n.lane];
        float big = Math.min(r.width() * 0.75f, 64 * dp);
        if (n.lane == MID) { middle(c, r.centerX(), y, big); continue; }
        if (n.lane > MID) { pair(c, n.lane, false, r.centerX(), y, big); continue; }
        if (ssv != null && n.kind == Ssv3.BULLET) mark(c, n.kind, r.centerX(), y, big);
        skin.draw(c, (ssv != null && n.kind == Ssv3.SWORD ? "sword" : "note") + n.lane, (int) (t * 24) % skin.count("note" + n.lane), r.centerX(), y, big);
        if (ssv != null && n.kind == Ssv3.BULLET)
          text(c, "ยิง", r.centerX(), y + 5 * dp, 14, 0xffffffff);
      }
      if (fade < 255) c.restore();
      if (extra) push(t - LEAD);
      if (ssv != null) {
        for (; ssv.drain >= 1; ssv.drain--) if (health > 20) health--;
        health = Math.min(100, health + (int) ssv.heal);
        ssv.heal = 0;
        if (ssv.dead) health = 0;
      }
      if (health <= 0 || t >= end - 0.05f) {
        over = true;
        Select.earn(getContext(), score);  // ได้เงินเท่าคะแนน ทั้งแพ้และชนะ
        lost = health <= 0;
        lostAt = clock;
        stop();
      }
    } else if (!dying()) {
      text(c, lost ? "แพ้แล้ว" : "จบเพลง!", cx, b.top + bh * 0.42f, 34, 0xffffffff);
      box(c, cx - 80 * dp, b.bottom - 114 * dp, cx + 80 * dp, b.bottom - 70 * dp, 8 * dp, 0xff2ea043);
      text(c, "เล่นอีกครั้ง", cx, b.bottom - 84 * dp, 20, 0xffffffff);
      box(c, cx - 80 * dp, b.bottom - 58 * dp, cx + 80 * dp, b.bottom - 14 * dp, 8 * dp, 0xffdc5032);
      text(c, "กลับเมนู", cx, b.bottom - 28 * dp, 20, 0xffffffff);
    }
    postInvalidateOnAnimation();
  }
}
