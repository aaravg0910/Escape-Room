/*
* Project 4.1.5: Escape Room Revisited
*
* V3.0 — Enhanced Edition
* Copyright(c) 2024 PLTW to present. All rights reserved
*/
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Font;
import java.awt.GradientPaint;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Image;
import java.awt.Point;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.event.KeyEvent;
import java.awt.event.KeyListener;
import java.io.File;
import java.io.FileWriter;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Random;
import java.util.Scanner;
import javax.imageio.ImageIO;
import javax.swing.JComponent;
import javax.swing.JFrame;
import javax.swing.JOptionPane;

/**
 * Enhanced Escape Room game featuring:
 *  - Multiple-choice AP Precalculus questions with varied point values
 *  - Randomised question pool (no repeats per session)
 *  - Jump command (Space) to leap over walls
 *  - Level-coloured, brick-textured walls
 *  - Streak-bonus system: 3 correct in a row earns bonus points
 *  - Hint system: press I to reveal the first letter (-3 pts)
 *  - Automatic level progression
 */
public class GameGUI extends JComponent implements KeyListener
{
  static final long serialVersionUID = 415L;

  // ── Board constants ──────────────────────────────────────────────────────
  private static final int WIDTH      = 510;
  private static final int HEIGHT     = 360;
  private static final int SPACE_SIZE = 60;
  private static final int GRID_W     = 8;
  private static final int GRID_H     = 5;
  private static final int MOVE       = 60;
  private static final int MAX_LEVEL  = 5;   // quiz.txt needs 15 lines

  // ── Swing / images ───────────────────────────────────────────────────────
  private JFrame frame;
  private Image  bgImage;
  private Image  prizeImage;
  private Image  playerImg;
  private Image  playerQImg;

  // ── Player state ─────────────────────────────────────────────────────────
  private int   currX = 15, currY = 15;
  private int   lastDirX = 0, lastDirY = 0;   // for jump direction
  private boolean atPrize;
  private Point playerLoc;
  private int   playerSteps;

  // ── Board elements ───────────────────────────────────────────────────────
  private int         numWalls    = 8;
  private int         playerLevel = 1;
  private Rectangle[] walls;
  private Rectangle[] prizes;

  // ── Quiz ─────────────────────────────────────────────────────────────────
  // Each entry: [question, optA, optB, optC, optD, correctLetter, pointValue]
  private ArrayList<String[]> questionPool;   // shuffled master list
  private int questionIndex = 0;              // walks forward each coin

  // ── Scoring ──────────────────────────────────────────────────────────────
  private int goodMove    =  1;
  private int offGridPen  =  5;
  private int hitWallPen  =  5;
  private int wrongAnsPen =  7;
  private int hintCost    =  3;
  private int score       =  0;

  // ── Streak system (NEW) ──────────────────────────────────────────────────
  private int  correctStreak  = 0;   // consecutive correct answers
  private int  streakBonus3   = 5;   // bonus for 3-streak
  private int  streakBonus5   = 10;  // bonus for 5-streak

  // ── Level wall colours ───────────────────────────────────────────────────
  private static final Color[] WALL_COLOURS = {
    new Color(55,  55,  55),   // L1 charcoal
    new Color(20,  70, 140),   // L2 navy
    new Color(20, 110,  45),   // L3 forest green
    new Color(150, 30,  30),   // L4 crimson
    new Color(100, 20, 130),   // L5 purple
  };

  // ═══════════════════════════════════════════════════════════════════════════
  // Constructor
  // ═══════════════════════════════════════════════════════════════════════════
  public GameGUI() throws IOException
  {
    newPlayerLevel();
    createQuiz();
    createBoard();
  }

  // ═══════════════════════════════════════════════════════════════════════════
  // Initialisation helpers
  // ═══════════════════════════════════════════════════════════════════════════

  /**
   * Load quiz.txt into an ArrayList then SHUFFLE it so questions are random
   * every session and never repeat within a session.
   *
   * Format per line:
   *   question|A:opt|B:opt|C:opt|D:opt|correctLetter|points
   */
  private void createQuiz()
  {
    questionPool = new ArrayList<>();
    try
    {
      Scanner sc = new Scanner(new File("quiz.txt"));
      while (sc.hasNextLine())
      {
        String line = sc.nextLine().trim();
        if (!line.isEmpty())
        {
          String[] parts = line.split("\\|");
          if (parts.length == 7)
            questionPool.add(parts);
        }
      }
      sc.close();
    }
    catch (IOException e) { System.err.println("Could not read quiz.txt."); }

    // ── RANDOMISE: Fisher-Yates via Collections.shuffle ───────────────────
    Collections.shuffle(questionPool);
  }

  /**
   * Read playerLevel from level.txt; scale numWalls; fast-forward questionIndex
   * past questions already consumed in prior levels.
   */
  private void newPlayerLevel()
  {
    try
    {
      Scanner sc = new Scanner(new File("level.txt"));
      if (sc.hasNextInt())
        playerLevel = Math.max(1, Math.min(sc.nextInt(), MAX_LEVEL));
      sc.close();
    }
    catch (IOException e) { playerLevel = 1; }

    numWalls = 8 + (playerLevel - 1) * 2;

    // Each level n uses n questions; skip questions from earlier levels
    questionIndex = 0;
    for (int lvl = 1; lvl < playerLevel; lvl++)
      questionIndex += lvl;
  }

  /** Build the Swing window, load images, place prizes/walls, show welcome. */
  private void createBoard() throws IOException
  {
    prizes = new Rectangle[playerLevel];
    createPrizes();
    walls = new Rectangle[numWalls];
    createWalls();

    bgImage    = ImageIO.read(new File("grid.png"));
    prizeImage = ImageIO.read(new File("coin.png"));
    playerImg  = ImageIO.read(new File("player.png"));
    playerQImg = ImageIO.read(new File("playerQ.png"));

    playerLoc = new Point(currX, currY);

    frame = new JFrame();
    frame.setTitle("EscapeRoom  |  Level " + playerLevel);
    frame.setSize(WIDTH, HEIGHT);
    frame.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
    frame.add(this);
    frame.setVisible(true);
    frame.setResizable(false);
    frame.addKeyListener(this);

    checkForPrize();
    showMessage("Welcome to the Escape Room!  (Level " + playerLevel + ")\n\n"
        + "Collect " + playerLevel + " coin(s) to advance.\n\n"
        + "Controls:\n"
        + "  Move  : Arrow keys or W A S D\n"
        + "  Jump  : Space  (leaps 2 squares in last direction)\n"
        + "  Pickup: P  (stand on a coin first)\n"
        + "  Hint  : I  (reveals first letter, costs " + hintCost + " pts)\n"
        + "  Quit  : Q     Help : H");
  }

  // ═══════════════════════════════════════════════════════════════════════════
  // Key handling
  // ═══════════════════════════════════════════════════════════════════════════
  @Override
  public void keyPressed(KeyEvent e)
  {
    int key = e.getKeyCode();

    // ── P: pick up coin ───────────────────────────────────────────────────
    if (key == KeyEvent.VK_P)
    {
      if (!atPrize)
      {
        showMessage("No coin here!\nWalk onto a gold coin, then press P.");
        return;
      }

      String[] q        = questionPool.get(questionIndex);
      String question   = q[0];
      String optA       = q[1].substring(2);   // strip "A:"
      String optB       = q[2].substring(2);
      String optC       = q[3].substring(2);
      String optD       = q[4].substring(2);
      String correct    = q[5].trim().toUpperCase();
      int    pointValue = Integer.parseInt(q[6].trim());

      // Build multiple-choice dialog
      String[] options = { "A: " + optA, "B: " + optB,
                           "C: " + optC, "D: " + optD };
      String prompt = "Level " + playerLevel
          + "   |   Score: " + score
          + "   |   Worth: " + pointValue + " pts\n\n"
          + question + "\n";

      int choice = JOptionPane.showOptionDialog(
          frame, prompt, "Question " + (questionIndex + 1),
          JOptionPane.DEFAULT_OPTION, JOptionPane.QUESTION_MESSAGE,
          null, options, options[0]);

      if (choice < 0) return;   // dialog closed without answering

      String chosen = String.valueOf((char)('A' + choice));

      if (chosen.equals(correct))
      {
        score += pointValue;
        questionIndex++;
        correctStreak++;
        pickupPrize();
        checkForPrize();

        // ── Streak bonus ─────────────────────────────────────────────────
        String streakMsg = "";
        if (correctStreak == 3)
        {
          score += streakBonus3;
          streakMsg = "\nStreak Bonus x3!  +" + streakBonus3 + " pts";
        }
        else if (correctStreak == 5 || (correctStreak > 5 && correctStreak % 5 == 0))
        {
          score += streakBonus5;
          streakMsg = "\nStreak Bonus x" + correctStreak + "!  +" + streakBonus5 + " pts";
        }

        // Check level complete
        boolean levelDone = true;
        for (Rectangle p : prizes)
          if (p.getWidth() > 0) { levelDone = false; break; }

        if (levelDone)
          advanceLevel();
        else
          showMessage("Correct!  +" + pointValue + " pts" + streakMsg
              + "\nStreak: " + correctStreak
              + "\nScore: " + score + "\n\nFind the next coin!");
      }
      else
      {
        score -= wrongAnsPen;
        correctStreak = 0;   // reset streak
        showMessage("Wrong!  The correct answer was " + correct + ".\n"
            + "-" + wrongAnsPen + " pts  |  Score: " + score
            + "\nStreak reset to 0.");
      }
    }

    // ── I: hint (NEW) ────────────────────────────────────────────────────
    if (key == KeyEvent.VK_I)
    {
      if (!atPrize)
      {
        showMessage("Stand on a coin first to use a hint.");
        return;
      }
      score -= hintCost;
      String correct = questionPool.get(questionIndex)[5].trim().toUpperCase();
      // Find which option is correct and show first letter of its text
      int idx = correct.charAt(0) - 'A';        // 0-3
      String optText = questionPool.get(questionIndex)[idx + 1].substring(2);
      showMessage("Hint  (-" + hintCost + " pts)\n"
          + "The correct answer starts with: "
          + optText.substring(0, 1).toUpperCase()
          + "\nScore: " + score);
    }

    // ── Space: JUMP (NEW) ─────────────────────────────────────────────────
    if (key == KeyEvent.VK_SPACE)
    {
      if (lastDirX == 0 && lastDirY == 0)
      {
        showMessage("Move in a direction first, then press Space to jump!");
        return;
      }
      jumpPlayer();
    }

    // ── Q: quit ───────────────────────────────────────────────────────────
    if (key == KeyEvent.VK_Q)
    {
      int confirm = JOptionPane.showConfirmDialog(frame,
          "Quit the game?\nCurrent score: " + score, "Quit",
          JOptionPane.YES_NO_OPTION);
      if (confirm == JOptionPane.YES_OPTION)
      {
        saveLevel();
        setVisible(false);
        frame.dispose();
      }
    }

    // ── H: help ───────────────────────────────────────────────────────────
    if (key == KeyEvent.VK_H)
    {
      showMessage("Controls:\n"
          + "  Move        : Arrow keys or W A S D\n"
          + "  Jump        : Space (2 squares, ignores walls)\n"
          + "  Pick up coin: P  (must stand on coin)\n"
          + "  Hint        : I  (first letter of answer, -" + hintCost + " pts)\n"
          + "  Quit        : Q     Help : H\n\n"
          + "Scoring:\n"
          + "  Each question: varies (5 / 10 / 15 pts)\n"
          + "  Wrong answer : -" + wrongAnsPen + " pts\n"
          + "  Hit wall     : -" + hitWallPen  + " pts\n"
          + "  Off grid     : -" + offGridPen  + " pts\n"
          + "  Each step    : -1 pt  (deducted at level end)\n\n"
          + "Streak Bonus:\n"
          + "  3 correct in a row : +" + streakBonus3 + " pts\n"
          + "  5 correct in a row : +" + streakBonus5 + " pts\n\n"
          + "Current level : " + playerLevel + "\n"
          + "Current score : " + score + "\n"
          + "Streak        : " + correctStreak);
    }

    // ── Movement ─────────────────────────────────────────────────────────
    if (key == KeyEvent.VK_DOWN  || key == KeyEvent.VK_S)
    { lastDirX = 0; lastDirY =  1; score += movePlayer(0,  MOVE); }
    if (key == KeyEvent.VK_UP    || key == KeyEvent.VK_W)
    { lastDirX = 0; lastDirY = -1; score += movePlayer(0, -MOVE); }
    if (key == KeyEvent.VK_LEFT  || key == KeyEvent.VK_A)
    { lastDirX = -1; lastDirY = 0; score += movePlayer(-MOVE, 0); }
    if (key == KeyEvent.VK_RIGHT || key == KeyEvent.VK_D)
    { lastDirX =  1; lastDirY = 0; score += movePlayer( MOVE, 0); }
  }

  @Override public void keyReleased(KeyEvent e) { checkForPrize(); }
  @Override public void keyTyped(KeyEvent e)    { }

  // ═══════════════════════════════════════════════════════════════════════════
  // Jump (REINSTATED + ENHANCED)
  // ═══════════════════════════════════════════════════════════════════════════

  /**
   * Jump 2 squares in the last direction moved, ignoring walls.
   * Bounded by the grid; costs no score but counts as 2 steps.
   */
  private void jumpPlayer()
  {
    int newX = currX + lastDirX * 2 * MOVE;
    int newY = currY + lastDirY * 2 * MOVE;

    // Clamp to grid
    newX = Math.max(0, Math.min(newX, WIDTH  - SPACE_SIZE));
    newY = Math.max(0, Math.min(newY, HEIGHT - SPACE_SIZE));

    playerSteps += 2;
    currX = newX;
    currY = newY;
    playerLoc.setLocation(currX, currY);
    repaint();
    checkForPrize();
  }

  // ═══════════════════════════════════════════════════════════════════════════
  // Level management
  // ═══════════════════════════════════════════════════════════════════════════

  /**
   * Automatically called when the last coin on a level is collected.
   * Applies step penalty, shows summary, then loads next level or ends game.
   */
  private void advanceLevel()
  {
    score -= playerSteps;

    if (playerLevel >= MAX_LEVEL)
    {
      showMessage("You beat all " + MAX_LEVEL + " levels!\n"
          + "Final score : " + score + "\n"
          + "Best streak : " + correctStreak + "\nCongratulations!");
      saveLevel();
      setVisible(false);
      frame.dispose();
      return;
    }

    showMessage("Level " + playerLevel + " complete!\n"
        + "Steps penalty  : -" + playerSteps + "\n"
        + "Score so far   : " + score + "\n"
        + "Current streak : " + correctStreak + "\n\n"
        + "Get ready for Level " + (playerLevel + 1) + "!");

    playerLevel++;
    numWalls    = 8 + (playerLevel - 1) * 2;
    playerSteps = 0;
    currX       = 15;
    currY       = 15;
    lastDirX    = 0;
    lastDirY    = 0;
    playerLoc.setLocation(currX, currY);

    prizes = new Rectangle[playerLevel];
    createPrizes();
    walls  = new Rectangle[numWalls];
    createWalls();

    saveLevel();
    frame.setTitle("EscapeRoom  |  Level " + playerLevel);

    atPrize = false;
    checkForPrize();
    repaint();

    showMessage("Level " + playerLevel + "  —  collect " + playerLevel + " coin(s).\n"
        + "Score: " + score + "   Streak: " + correctStreak + "\nGood luck!");
  }

  private void saveLevel()
  {
    try { FileWriter fw = new FileWriter("level.txt"); fw.write(playerLevel + "\n"); fw.close(); }
    catch (IOException e) { System.err.println("Could not save level."); }
  }

  // ═══════════════════════════════════════════════════════════════════════════
  // Movement
  // ═══════════════════════════════════════════════════════════════════════════

  private int movePlayer(int incrx, int incry)
  {
    int newX = currX + incrx;
    int newY = currY + incry;

    if ((newX < 0 || newX > WIDTH - SPACE_SIZE) || (newY < 0 || newY > HEIGHT - SPACE_SIZE))
    {
      showMessage("You have tried to go off the grid!");
      return -offGridPen;
    }

    for (Rectangle r : walls)
    {
      int sx = (int)r.getX(), ex = sx + (int)r.getWidth();
      int sy = (int)r.getY(), ey = sy + (int)r.getHeight();

      if (incrx >  0 && currX <= sx && sx <= newX && currY >= sy && currY <= ey)
      { showMessage("A wall is in the way!"); return -hitWallPen; }
      if (incrx <  0 && currX >= sx && sx >= newX && currY >= sy && currY <= ey)
      { showMessage("A wall is in the way!"); return -hitWallPen; }
      if (incry >  0 && currY <= sy && sy <= newY && currX >= sx && currX <= ex)
      { showMessage("A wall is in the way!"); return -hitWallPen; }
      if (incry <  0 && currY >= sy && sy >= newY && currX >= sx && currX <= ex)
      { showMessage("A wall is in the way!"); return -hitWallPen; }
    }

    playerSteps++;
    currX += incrx;
    currY += incry;
    playerLoc.setLocation(currX, currY);
    repaint();
    return goodMove;
  }

  // ═══════════════════════════════════════════════════════════════════════════
  // Prize helpers
  // ═══════════════════════════════════════════════════════════════════════════

  private void checkForPrize()
  {
    double px = playerLoc.getX(), py = playerLoc.getY();
    for (Rectangle r : prizes)
    {
      if (r.getWidth() > 0 && r.contains(px, py))
      { atPrize = true; repaint(); return; }
    }
    atPrize = false;
    repaint();
  }

  private void pickupPrize()
  {
    double px = playerLoc.getX(), py = playerLoc.getY();
    for (Rectangle p : prizes)
    {
      if (p.getWidth() > 0 && p.contains(px, py))
      { p.setSize(0, 0); atPrize = false; repaint(); return; }
    }
  }

  // ═══════════════════════════════════════════════════════════════════════════
  // Board building
  // ═══════════════════════════════════════════════════════════════════════════

  private void createPrizes()
  {
    int s = SPACE_SIZE;
    Random rand = new Random();
    for (int n = 0; n < playerLevel; n++)
    {
      int h = rand.nextInt(GRID_H), w = rand.nextInt(GRID_W);
      Rectangle r = new Rectangle(w*s+15, h*s+15, 15, 15);
      for (Rectangle p : prizes)
        while (p != null && p.equals(r))
        {
          h = rand.nextInt(GRID_H); w = rand.nextInt(GRID_W);
          r = new Rectangle(w*s+15, h*s+15, 15, 15);
        }
      prizes[n] = r;
    }
  }

  private void createWalls()
  {
    int s = SPACE_SIZE;
    Random rand = new Random();
    for (int n = 0; n < numWalls; n++)
    {
      int h = rand.nextInt(GRID_H), w = rand.nextInt(GRID_W);
      walls[n] = (rand.nextInt(2) == 0)
          ? new Rectangle(w*s+s-5, h*s,     8, s)   // vertical
          : new Rectangle(w*s,     h*s+s-5, s, 8);  // horizontal
    }
  }

  // ═══════════════════════════════════════════════════════════════════════════
  // Dialogs
  // ═══════════════════════════════════════════════════════════════════════════

  private void showMessage(String str)
  { JOptionPane.showMessageDialog(frame, str); }

  // ═══════════════════════════════════════════════════════════════════════════
  // Painting  — ENHANCED walls, streak glow, HUD
  // ═══════════════════════════════════════════════════════════════════════════

  @Override
  public void paintComponent(Graphics g)
  {
    super.paintComponent(g);
    Graphics2D g2 = (Graphics2D) g;
    g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);

    // ── Background grid ───────────────────────────────────────────────────
    g.drawImage(bgImage, 0, 0, null);

    // ── Coins ─────────────────────────────────────────────────────────────
    for (Rectangle p : prizes)
      if (p.getWidth() > 0)
        g.drawImage(prizeImage, (int)p.getX(), (int)p.getY(), null);

    // ── Walls — coloured + brick texture (ENHANCED) ───────────────────────
    Color wallCol = WALL_COLOURS[Math.min(playerLevel - 1, WALL_COLOURS.length - 1)];
    Color wallHi  = wallCol.brighter().brighter();

    for (Rectangle r : walls)
    {
      int rx = (int)r.getX(), ry = (int)r.getY();
      int rw = (int)r.getWidth(), rh = (int)r.getHeight();

      // Gradient fill for 3-D look
      GradientPaint gp = new GradientPaint(rx, ry, wallHi, rx + rw, ry + rh, wallCol);
      g2.setPaint(gp);
      g2.fillRect(rx, ry, rw, rh);

      // Brick mortar lines
      g2.setColor(new Color(255, 255, 255, 60));
      g2.setStroke(new BasicStroke(1f));
      if (rh > rw)   // vertical wall
      {
        for (int ly = ry + 12; ly < ry + rh; ly += 12)
          g2.drawLine(rx, ly, rx + rw, ly);
      }
      else           // horizontal wall
      {
        for (int lx = rx + 12; lx < rx + rw; lx += 12)
          g2.drawLine(lx, ry, lx, ry + rh);
      }

      // Outer border
      g2.setColor(wallCol.darker());
      g2.setStroke(new BasicStroke(1.5f));
      g2.drawRect(rx, ry, rw, rh);
    }

    // ── Streak glow around player when streak >= 3 (NEW) ──────────────────
    if (correctStreak >= 3)
    {
      int glowSize = 4 + (correctStreak / 3);   // glow grows with streak
      Color glowCol = (correctStreak >= 5)
          ? new Color(255, 215, 0, 140)          // gold for 5+
          : new Color(100, 220, 100, 120);        // green for 3+
      g2.setColor(glowCol);
      g2.fillRoundRect(currX - glowSize, currY - glowSize,
                       40 + glowSize * 2, 40 + glowSize * 2,
                       10, 10);
    }

    // ── Player sprite ─────────────────────────────────────────────────────
    g.drawImage(atPrize ? playerQImg : playerImg, currX, currY, 40, 40, null);

    // ── HUD: score + streak (NEW) ─────────────────────────────────────────
    g2.setFont(new Font("SansSerif", Font.BOLD, 11));
    String hud = "Score: " + score + "   Streak: " + correctStreak
               + "   Steps: " + playerSteps + "   Level: " + playerLevel;
    // Shadow
    g2.setColor(new Color(0, 0, 0, 180));
    g2.drawString(hud, 6, HEIGHT - 12);
    // Text
    g2.setColor(Color.WHITE);
    g2.drawString(hud, 5, HEIGHT - 13);

    playerLoc.setLocation(currX, currY);
  }
}