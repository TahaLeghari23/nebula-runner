import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Point;
import java.awt.RenderingHints;
import java.awt.Shape;
import java.awt.event.ActionEvent;
import java.awt.event.KeyAdapter;
import java.awt.event.KeyEvent;
import java.awt.geom.AffineTransform;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Path2D;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Random;
import javax.imageio.ImageIO;
import javax.swing.AbstractAction;
import javax.swing.JFrame;
import javax.swing.JPanel;
import javax.swing.KeyStroke;
import javax.swing.SwingUtilities;
import javax.swing.Timer;

public class SpaceShooter {
    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> {
            JFrame frame = new JFrame("Nebula Runner");
            frame.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
            frame.setResizable(false);
            frame.add(new GamePanel());
            frame.pack();
            frame.setLocationRelativeTo(null);
            frame.setVisible(true);
        });
    }
}

class GamePanel extends JPanel {
    private static final int WIDTH = 960;
    private static final int HEIGHT = 640;
    private static final int PLAYER_SIZE = 30;
    private static final double MOVE_SPEED = 9.2;
    private static final double BOOST_MOVE_SPEED = 16.4;
    private static final double BASE_SCROLL_SPEED = 4.0;
    private static final double BOOST_SCROLL_SPEED = 9.0;
    private static final int CRASH_DURATION_TICKS = 65;
    private static final int SCREEN_SHAKE_DURATION_TICKS = 44;
    private static final String HUD_FONT = "Kristen ITC";

    private final Random random = new Random();
    private final List<Star> stars = new ArrayList<>();
    private final List<Bullet> bullets = new ArrayList<>();
    private final List<EnemyBeam> enemyBeams = new ArrayList<>();
    private final List<Enemy> enemies = new ArrayList<>();
    private final List<Meteor> meteors = new ArrayList<>();
    private final List<Planet> planets = new ArrayList<>();
    private final List<Pickup> pickups = new ArrayList<>();
    private final List<BoostZone> boostZones = new ArrayList<>();
    private final List<Spark> sparks = new ArrayList<>();

    private final boolean[] keys = new boolean[256];
    private final Timer timer;
    private BufferedImage playerImage;
    private BufferedImage enemyImage;
    private BufferedImage fuelImage;
    private BufferedImage ammoImage;
    private BufferedImage healthPickupImage;
    private BufferedImage boostImage;
    private BufferedImage heroBeamImage;
    private BufferedImage enemyBeamImage;
    private BufferedImage starImage;
    private BufferedImage healthBarImage;
    private BufferedImage ammoBarImage;
    private BufferedImage fuelBarImage;
    private BufferedImage tryAgainImage;
    private BufferedImage[] crashImages;
    private BufferedImage[] meteorImages;
    private BufferedImage[] planetImages;
    private double playerX = WIDTH * 0.22;
    private double playerY = HEIGHT * 0.5;
    private double playerVX = 0;
    private double playerVY = 0;
    private int fuel = 100;
    private int ammo = 32;
    private int health = 100;
    private int score = 0;
    private int highScore = 0;
    private int wave = 1;
    private int ticks = 0;
    private int invulnerableTicks = 0;
    private int shootCooldown = 0;
    private int boostTicks = 0;
    private int crashTicks = 0;
    private int screenShakeTicks = 0;
    private boolean paused = false;
    private boolean gameOver = false;
    private boolean highScoreSaved = false;
    private boolean crashing = false;

    GamePanel() {
        setPreferredSize(new Dimension(WIDTH, HEIGHT));
        setBackground(new Color(6, 8, 18));
        setFocusable(true);
        loadAssets();
        loadHighScore();

        for (int i = 0; i < 75; i++) {
            stars.add(new Star(random.nextInt(WIDTH), random.nextInt(HEIGHT), 0.4 + random.nextDouble() * 2.2));
        }
        addKeyListener(new KeyAdapter() {
            @Override
            public void keyPressed(KeyEvent e) {
                int code = e.getKeyCode();
                if (code < keys.length) {
                    keys[code] = true;
                }
                if (code == KeyEvent.VK_P) {
                    paused = !paused;
                }
                if (code == KeyEvent.VK_R && gameOver) {
                    resetGame();
                }
            }

            @Override
            public void keyReleased(KeyEvent e) {
                int code = e.getKeyCode();
                if (code < keys.length) {
                    keys[code] = false;
                }
            }
        });

        getInputMap(WHEN_IN_FOCUSED_WINDOW).put(KeyStroke.getKeyStroke("SPACE"), "shoot");
        getActionMap().put("shoot", new AbstractAction() {
            @Override
            public void actionPerformed(ActionEvent e) {
                fireBullet();
            }
        });

        timer = new Timer(16, e -> {
            if (!paused && !gameOver) {
                updateGame();
            }
            repaint();
        });
        timer.start();
    }

    private void resetGame() {
        bullets.clear();
        enemyBeams.clear();
        enemies.clear();
        meteors.clear();
        planets.clear();
        pickups.clear();
        boostZones.clear();
        sparks.clear();
        playerX = WIDTH * 0.22;
        playerY = HEIGHT * 0.5;
        playerVX = 0;
        playerVY = 0;
        fuel = 100;
        ammo = 32;
        health = 100;
        score = 0;
        wave = 1;
        ticks = 0;
        invulnerableTicks = 90;
        shootCooldown = 0;
        boostTicks = 0;
        crashTicks = 0;
        screenShakeTicks = 0;
        gameOver = false;
        highScoreSaved = false;
        crashing = false;
        paused = false;
    }

    private void updateGame() {
        ticks++;
        if (shootCooldown > 0) shootCooldown--;
        if (invulnerableTicks > 0) invulnerableTicks--;
        if (crashing) {
            updateCrash();
            return;
        }

        updateStars();
        updatePlayer();
        spawnObjects();
        updateBullets();
        updateEnemies();
        updateEnemyBeams();
        updateMeteors();
        updatePlanets();
        updatePickups();
        updateSparks();
        handleCollisions();
        if (ticks % 3 == 0) {
            score++;
        }

        if (fuel <= 0 || health <= 0) {
            endGame();
        }
    }

    private void updateStars() {
        for (Star star : stars) {
            star.x -= star.speed * currentScrollSpeed();
            if (star.x < 0) {
                star.x = WIDTH + random.nextInt(80);
                star.y = random.nextInt(HEIGHT);
            }
        }
    }

    private void updatePlayer() {
        playerVX = 0;
        playerVY = 0;
        double moveSpeed = currentMoveSpeed();
        if (isDown(KeyEvent.VK_W) || isDown(KeyEvent.VK_UP)) {
            playerVY -= moveSpeed;
        }
        if (isDown(KeyEvent.VK_S) || isDown(KeyEvent.VK_DOWN)) {
            playerVY += moveSpeed;
        }

        if (playerVY != 0) {
            if (ticks % 8 == 0) {
                fuel = Math.max(0, fuel - 1);
            }
            if (ticks % 2 == 0) {
                sparks.add(new Spark(playerX - 18, playerY + random.nextInt(16) - 8, -2.5, random.nextDouble() * 1.6 - 0.8, new Color(255, 165, 72), 18));
            }
        }

        playerX = WIDTH * 0.22;
        playerY = clamp(playerY + playerVY, PLAYER_SIZE + 24, HEIGHT - PLAYER_SIZE);
    }

    private void spawnObjects() {
        if (ticks % Math.max(55, 150 - wave * 6) == 0) {
            enemies.add(new Enemy(WIDTH + 40, randomY(70), wave));
        }
        if (ticks % Math.max(8, 22 - wave) == 0) {
            meteors.add(new Meteor(WIDTH + 50, randomY(50), 18 + random.nextInt(30), wave));
        }
        if (ticks > 450 && ticks % 1250 == 0) {
            spawnPlanet();
        }
        if (ticks % 307 == 0) {
            pickups.add(new Pickup(WIDTH + 40, randomY(55), PickupType.FUEL));
        }
        if (ticks % 257 == 0) {
            pickups.add(new Pickup(WIDTH + 40, randomY(55), PickupType.AMMO));
        }
        if (ticks % 520 == 0) {
            pickups.add(new Pickup(WIDTH + 40, randomY(55), PickupType.HEALTH));
        }
        if (ticks / 900 + 1 > wave) {
            wave++;
        }
    }

    private void updateBullets() {
        Iterator<Bullet> iterator = bullets.iterator();
        while (iterator.hasNext()) {
            Bullet bullet = iterator.next();
            bullet.x += bullet.vx;
            bullet.y += bullet.vy;
            bullet.life--;
            if (bullet.x > WIDTH + 40 || bullet.life <= 0) {
                iterator.remove();
            }
        }
    }

    private void updateEnemies() {
        Iterator<Enemy> iterator = enemies.iterator();
        while (iterator.hasNext()) {
            Enemy enemy = iterator.next();
            enemy.phase += 0.08;
            if (enemy.fireCooldown > 0) {
                enemy.fireCooldown--;
            }
            enemy.x -= enemy.speed + currentScrollSpeed();
            enemy.y += Math.sin(enemy.phase) * 1.7;
            if (enemy.fireCooldown <= 0 && enemy.x > playerX + 80) {
                double startX = enemy.x - 38;
                double startY = enemy.y;
                double dx = playerX - startX;
                double dy = playerY - startY;
                double distance = Math.max(1, Math.hypot(dx, dy));
                double beamSpeed = 16.5 + wave * 0.3375;
                enemyBeams.add(new EnemyBeam(startX, startY, dx / distance * beamSpeed, dy / distance * beamSpeed));
                enemy.fireCooldown = Math.max(8, 18 - wave) + random.nextInt(8);
            }
            if (enemy.x < -70 || enemy.health <= 0) {
                iterator.remove();
            }
        }
    }

    private void updateEnemyBeams() {
        Iterator<EnemyBeam> iterator = enemyBeams.iterator();
        while (iterator.hasNext()) {
            EnemyBeam beam = iterator.next();
            beam.steerToward(playerX, playerY);
            beam.x += beam.vx;
            beam.y += beam.vy;
            beam.life--;
            if (beam.x < -60 || beam.y < -40 || beam.y > HEIGHT + 40 || beam.life <= 0) {
                iterator.remove();
            }
        }
    }

    private void updateMeteors() {
        Iterator<Meteor> iterator = meteors.iterator();
        while (iterator.hasNext()) {
            Meteor meteor = iterator.next();
            meteor.x -= meteor.speed + currentScrollSpeed();
            meteor.y += meteor.drift;
            meteor.rotation += meteor.spin;
            if (meteor.x < -90) {
                iterator.remove();
            }
        }
    }

    private void updatePlanets() {
        Iterator<Planet> iterator = planets.iterator();
        while (iterator.hasNext()) {
            Planet planet = iterator.next();
            planet.x -= planet.speed + currentScrollSpeed() * 0.55;
            if (planet.x < -planet.radius - 80) {
                iterator.remove();
            }
        }
    }

    private void updatePickups() {
        Iterator<Pickup> iterator = pickups.iterator();
        while (iterator.hasNext()) {
            Pickup pickup = iterator.next();
            pickup.x -= pickup.speed + currentScrollSpeed();
            pickup.pulse += 0.1;
            if (pickup.x < -40) {
                iterator.remove();
            }
        }
    }

    private void updateBoostZones() {
        Iterator<BoostZone> iterator = boostZones.iterator();
        while (iterator.hasNext()) {
            BoostZone zone = iterator.next();
            zone.x -= 1.25 + currentScrollSpeed();
            zone.pulse += 0.045;
            if (zone.x < -160) {
                iterator.remove();
            }
        }
    }

    private void updateSparks() {
        Iterator<Spark> iterator = sparks.iterator();
        while (iterator.hasNext()) {
            Spark spark = iterator.next();
            spark.x += spark.vx;
            spark.y += spark.vy;
            spark.life--;
            if (spark.life <= 0) {
                iterator.remove();
            }
        }
    }

    private void handleCollisions() {
        Iterator<Bullet> bulletIterator = bullets.iterator();
        while (bulletIterator.hasNext()) {
            Bullet bullet = bulletIterator.next();
            boolean spent = false;
            for (Enemy enemy : enemies) {
                if (distance(bullet.x, bullet.y, enemy.x, enemy.y) < 25) {
                    enemy.health -= 20;
                    spent = true;
                    burst(bullet.x, bullet.y, new Color(111, 231, 255), 9);
                    if (enemy.health <= 0) {
                        burst(enemy.x, enemy.y, new Color(255, 84, 126), 24);
                    }
                    break;
                }
            }
            if (!spent) {
                for (Meteor meteor : meteors) {
                    if (distance(bullet.x, bullet.y, meteor.x, meteor.y) < meteor.radius) {
                        meteor.health -= 12;
                        spent = true;
                        burst(bullet.x, bullet.y, new Color(236, 209, 151), 7);
                        if (meteor.health <= 0) {
                            burst(meteor.x, meteor.y, new Color(183, 137, 88), 18);
                        }
                        break;
                    }
                }
            }
            if (spent) {
                bulletIterator.remove();
            }
        }

        meteors.removeIf(meteor -> meteor.health <= 0);

        Iterator<EnemyBeam> beamIterator = enemyBeams.iterator();
        while (beamIterator.hasNext()) {
            EnemyBeam beam = beamIterator.next();
            if (distance(playerX, playerY, beam.x, beam.y) < 25 && invulnerableTicks == 0) {
                health -= 12;
                invulnerableTicks = 34;
                burst(playerX, playerY, new Color(255, 54, 76), 18);
                beamIterator.remove();
            }
        }

        Iterator<Enemy> enemyIterator = enemies.iterator();
        while (enemyIterator.hasNext()) {
            Enemy enemy = enemyIterator.next();
            if (distance(playerX, playerY, enemy.x, enemy.y) < 30 && invulnerableTicks == 0) {
                health -= 20;
                enemyIterator.remove();
                invulnerableTicks = 60;
                burst(playerX, playerY, new Color(255, 83, 83), 24);
            }
        }

        Iterator<Meteor> meteorIterator = meteors.iterator();
        while (meteorIterator.hasNext()) {
            Meteor meteor = meteorIterator.next();
            if (distance(playerX, playerY, meteor.x, meteor.y) < meteor.radius + 16 && invulnerableTicks == 0) {
                health -= 16;
                fuel = Math.max(0, fuel - 8);
                meteorIterator.remove();
                invulnerableTicks = 48;
                burst(playerX, playerY, new Color(255, 120, 68), 22);
            }
        }

        for (Planet planet : planets) {
            if (distance(playerX, playerY, planet.x, planet.y) < planet.radius + 12) {
                startPlanetCrash(planet);
                return;
            }
        }

        Iterator<Pickup> pickupIterator = pickups.iterator();
        while (pickupIterator.hasNext()) {
            Pickup pickup = pickupIterator.next();
            if (distance(playerX, playerY, pickup.x, pickup.y) < 28) {
                if (pickup.type == PickupType.FUEL) {
                    fuel = Math.min(100, fuel + 36);
                } else if (pickup.type == PickupType.AMMO) {
                    ammo = Math.min(60, ammo + 22);
                } else {
                    health = Math.min(100, health + 30);
                }
                burst(pickup.x, pickup.y, pickup.type.color, 18);
                pickupIterator.remove();
            }
        }

    }

    private void fireBullet() {
        if (gameOver || paused || shootCooldown > 0 || ammo <= 0) {
            return;
        }
        ammo--;
        shootCooldown = 9;
        bullets.add(new Bullet(playerX + 34, playerY, 40.0, 0));
        sparks.add(new Spark(playerX + 30, playerY, 3, 0, new Color(125, 234, 255), 10));
    }

    private void endGame() {
        gameOver = true;
        if (!highScoreSaved) {
            if (score > highScore) {
                highScore = score;
                saveHighScore();
            }
            highScoreSaved = true;
        }
    }

    private void startPlanetCrash(Planet planet) {
        if (crashing) {
            return;
        }
        health = 0;
        crashing = true;
        crashTicks = CRASH_DURATION_TICKS;
        screenShakeTicks = SCREEN_SHAKE_DURATION_TICKS;
        playerVX = 0;
        playerVY = 0;
        burst(playerX, playerY, new Color(255, 65, 52), 46);
        burst((playerX + planet.x) * 0.5, (playerY + planet.y) * 0.5, new Color(255, 174, 38), 42);
        burst(planet.x, planet.y, new Color(255, 232, 91), 34);
    }

    private void updateCrash() {
        crashTicks--;
        if (screenShakeTicks > 0) {
            screenShakeTicks--;
        }
        updateStars();
        updateEnemyBeams();
        updateMeteors();
        updatePlanets();
        updatePickups();
        updateSparks();
        if (crashTicks % 5 == 0) {
            burst(playerX + random.nextInt(70) - 35, playerY + random.nextInt(70) - 35, new Color(255, 111, 45), 9);
        }
        if (crashTicks <= 0) {
            crashing = false;
            endGame();
        }
    }

    private void loadHighScore() {
        try {
            Path path = Path.of("space-shooter-highscore.txt");
            if (Files.exists(path)) {
                String text = Files.readString(path).trim();
                if (!text.isEmpty()) {
                    highScore = Integer.parseInt(text);
                }
            }
        } catch (IOException | NumberFormatException ignored) {
            highScore = 0;
        }
    }

    private void saveHighScore() {
        try {
            Files.writeString(Path.of("space-shooter-highscore.txt"), Integer.toString(highScore));
        } catch (IOException ignored) {
            // The game can still run if the score file cannot be written.
        }
    }

    private double currentScrollSpeed() {
        return BASE_SCROLL_SPEED;
    }

    private double currentMoveSpeed() {
        return MOVE_SPEED * Math.pow(1.2, score / 200);
    }

    private double randomY(int margin) {
        return margin + random.nextInt(HEIGHT - margin * 2);
    }

    private void spawnPlanet() {
        if (planets.size() >= 2) {
            return;
        }
        for (int attempt = 0; attempt < 12; attempt++) {
            int radius = 48 + random.nextInt(23);
            double x = WIDTH + 120 + random.nextInt(260);
            double y = radius + 60 + random.nextInt(HEIGHT - radius * 2 - 120);
            boolean tooClose = false;
            for (Planet planet : planets) {
                if (distance(x, y, planet.x, planet.y) < 300) {
                    tooClose = true;
                    break;
                }
            }
            if (!tooClose) {
                planets.add(new Planet(x, y, radius, choosePlanetImage()));
                return;
            }
        }
    }

    private void loadAssets() {
        playerImage = loadSprite("spaceship.png");
        enemyImage = loadSprite("enemy.png");
        fuelImage = loadSprite("fuel.png");
        ammoImage = loadSprite("ammo.png");
        healthPickupImage = loadSprite("health-pickup.png");
        boostImage = loadSprite("boost.png");
        heroBeamImage = loadSprite("hero-beam.png");
        enemyBeamImage = loadSprite("enemy-beam.png");
        starImage = loadSprite("star.png");
        healthBarImage = loadSprite("health.png");
        ammoBarImage = loadSprite("ammobar.png");
        fuelBarImage = loadSprite("fuelbar.png");
        tryAgainImage = loadSprite("try-again.png");
        crashImages = new BufferedImage[] {
            loadSprite("crash1.png"),
            loadSprite("crash2.png"),
            loadSprite("crash3.png")
        };
        meteorImages = new BufferedImage[] {
            loadSprite("meteor-1.png"),
            loadSprite("meteor-2.png"),
            loadSprite("meteor-3.png")
        };
        planetImages = new BufferedImage[] {
            loadSprite("planet-1.png"),
            loadSprite("planet-2.png"),
            loadSprite("planet-3.png"),
            loadSprite("planet-4.png"),
            loadSprite("planet-5.png"),
            loadSprite("planet-6.png"),
            loadSprite("planet-7.png")
        };
    }

    private BufferedImage loadSprite(String filename) {
        try {
            File file = new File(filename);
            if (!file.exists()) {
                file = new File("assets", filename);
            }
            BufferedImage source = ImageIO.read(file);
            if (source == null) {
                return null;
            }
            BufferedImage transparent = new BufferedImage(source.getWidth(), source.getHeight(), BufferedImage.TYPE_INT_ARGB);
            int minX = source.getWidth();
            int minY = source.getHeight();
            int maxX = -1;
            int maxY = -1;
            for (int y = 0; y < source.getHeight(); y++) {
                for (int x = 0; x < source.getWidth(); x++) {
                    int argb = source.getRGB(x, y);
                    int red = (argb >> 16) & 255;
                    int green = (argb >> 8) & 255;
                    int blue = argb & 255;
                    boolean background = red > 245 && green > 245 && blue > 245;
                    if (!background) {
                        transparent.setRGB(x, y, 0xFF000000 | (argb & 0x00FFFFFF));
                        minX = Math.min(minX, x);
                        minY = Math.min(minY, y);
                        maxX = Math.max(maxX, x);
                        maxY = Math.max(maxY, y);
                    }
                }
            }
            if (maxX < minX || maxY < minY) {
                return null;
            }
            int padding = 4;
            minX = Math.max(0, minX - padding);
            minY = Math.max(0, minY - padding);
            maxX = Math.min(source.getWidth() - 1, maxX + padding);
            maxY = Math.min(source.getHeight() - 1, maxY + padding);
            return transparent.getSubimage(minX, minY, maxX - minX + 1, maxY - minY + 1);
        } catch (IOException ex) {
            return null;
        }
    }

    private boolean isDown(int keyCode) {
        return keyCode < keys.length && keys[keyCode];
    }

    private void burst(double x, double y, Color color, int amount) {
        for (int i = 0; i < amount; i++) {
            double angle = random.nextDouble() * Math.PI * 2;
            double speed = 1.2 + random.nextDouble() * 4.2;
            sparks.add(new Spark(x, y, Math.cos(angle) * speed, Math.sin(angle) * speed, color, 18 + random.nextInt(18)));
        }
    }

    @Override
    protected void paintComponent(Graphics graphics) {
        super.paintComponent(graphics);
        Graphics2D g = (Graphics2D) graphics.create();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        if (screenShakeTicks > 0) {
            int shake = Math.max(1, screenShakeTicks / 6);
            g.translate(random.nextInt(shake * 2 + 1) - shake, random.nextInt(shake * 2 + 1) - shake);
        }
        drawSpace(g);
        drawPickups(g);
        drawPlanets(g);
        drawMeteors(g);
        drawEnemies(g);
        drawBullets(g);
        drawEnemyBeams(g);
        drawSparks(g);
        if (!crashing || crashTicks % 8 < 3) {
            drawPlayer(g);
        }
        if (crashing) {
            drawCrashOverlay(g);
        }
        drawHud(g);
        if (paused) {
            drawCenteredOverlay(g, "PAUSED", "Press P to resume");
        }
        if (gameOver) {
            drawGameOver(g);
        }
        g.dispose();
    }

    private void drawSpace(Graphics2D g) {
        g.setColor(Color.WHITE);
        g.fillRect(0, 0, WIDTH, HEIGHT);
        for (Star star : stars) {
            int size = (int) clamp(10 + star.speed * 8, 12, 30);
            if (starImage != null) {
                g.drawImage(starImage, (int) star.x, (int) star.y, size, size, null);
            } else {
                g.setColor(new Color(0, 149, 236));
                drawFallbackStar(g, (int) star.x, (int) star.y, size);
            }
        }
    }

    private void drawFallbackStar(Graphics2D g, int x, int y, int size) {
        Path2D star = new Path2D.Double();
        double center = size / 2.0;
        for (int i = 0; i < 10; i++) {
            double angle = -Math.PI / 2 + i * Math.PI / 5;
            double radius = i % 2 == 0 ? center : center * 0.42;
            double px = x + center + Math.cos(angle) * radius;
            double py = y + center + Math.sin(angle) * radius;
            if (i == 0) star.moveTo(px, py);
            else star.lineTo(px, py);
        }
        star.closePath();
        g.fill(star);
    }

    private void drawPlayer(Graphics2D g) {
        AffineTransform old = g.getTransform();
        g.translate(playerX, playerY);
        if (invulnerableTicks > 0 && ticks % 8 < 4) {
            g.setComposite(java.awt.AlphaComposite.SrcOver.derive(0.45f));
        }

        Path2D ship = new Path2D.Double();
        if (playerImage != null) {
            int w = 96;
            int h = 54;
            g.drawImage(playerImage, -w / 2, -h / 2, w, h, null);
        } else {
            ship.moveTo(24, 0);
            ship.lineTo(-18, -16);
            ship.lineTo(-9, 0);
            ship.lineTo(-18, 16);
            ship.closePath();
            g.setColor(boostTicks > 0 ? new Color(119, 255, 178) : new Color(87, 172, 255));
            g.fill(ship);
            g.setColor(Color.WHITE);
            g.setStroke(new BasicStroke(2f));
            g.draw(ship);
            g.setColor(new Color(19, 36, 64));
            g.fillOval(-2, -7, 14, 14);
        }
        g.setTransform(old);
        g.setComposite(java.awt.AlphaComposite.SrcOver);
    }

    private void drawCrashOverlay(Graphics2D g) {
        if (crashImages == null) {
            return;
        }
        int age = CRASH_DURATION_TICKS - crashTicks;
        double grow = 1.0 + age * 0.018;
        drawCrashImage(g, 0, playerX - 6, playerY - 2, 82 * grow, -0.25 + age * 0.02);
        drawCrashImage(g, 1, playerX + 8, playerY - 5, 64 * grow, 0.35 - age * 0.015);
        drawCrashImage(g, 2, playerX + 1, playerY + 7, 70 * grow, -0.55 + age * 0.01);
    }

    private void drawCrashImage(Graphics2D g, int index, double x, double y, double size, double rotation) {
        if (index >= crashImages.length || crashImages[index] == null) {
            return;
        }
        AffineTransform old = g.getTransform();
        g.translate(x, y);
        g.rotate(rotation);
        int drawSize = (int) size;
        g.drawImage(crashImages[index], -drawSize / 2, -drawSize / 2, drawSize, drawSize, null);
        g.setTransform(old);
    }

    private void drawBullets(Graphics2D g) {
        for (Bullet bullet : bullets) {
            if (heroBeamImage != null) {
                g.drawImage(heroBeamImage, (int) bullet.x - 10, (int) bullet.y - 10, 46, 20, null);
            } else {
                g.setColor(new Color(120, 235, 255));
                g.fillRoundRect((int) bullet.x - 2, (int) bullet.y - 3, 18, 6, 6, 6);
                g.setColor(new Color(255, 255, 255, 120));
                g.drawLine((int) bullet.x - 12, (int) bullet.y, (int) bullet.x, (int) bullet.y);
            }
        }
    }

    private void drawEnemyBeams(Graphics2D g) {
        for (EnemyBeam beam : enemyBeams) {
            if (enemyBeamImage != null) {
                drawImageCenteredRotated(g, enemyBeamImage, beam.x, beam.y, 52, 24, Math.atan2(beam.vy, beam.vx));
            } else {
                g.setColor(new Color(255, 55, 72));
                g.fillRoundRect((int) beam.x - 28, (int) beam.y - 4, 32, 8, 8, 8);
            }
        }
    }

    private void drawEnemies(Graphics2D g) {
        for (Enemy enemy : enemies) {
            AffineTransform old = g.getTransform();
            g.translate(enemy.x, enemy.y);
            if (enemyImage != null) {
                int w = 78;
                int h = 82;
                g.drawImage(enemyImage, -w / 2, -h / 2, w, h, null);
            } else {
                Path2D shape = new Path2D.Double();
                shape.moveTo(-24, -16);
                shape.lineTo(24, 0);
                shape.lineTo(-24, 16);
                shape.lineTo(-14, 0);
                shape.closePath();
                g.setColor(new Color(227, 57, 103));
                g.fill(shape);
                g.setColor(new Color(255, 202, 216));
                g.setStroke(new BasicStroke(2f));
                g.draw(shape);
                g.setColor(new Color(88, 12, 38));
                g.fillOval(-8, -6, 13, 12);
            }
            g.setTransform(old);
        }
    }

    private void drawImageCenteredRotated(Graphics2D g, BufferedImage image, double x, double y, int width, int height, double radians) {
        AffineTransform old = g.getTransform();
        g.translate(x, y);
        g.rotate(radians);
        g.drawImage(image, -width / 2, -height / 2, width, height, null);
        g.setTransform(old);
    }

    private void drawMeteors(Graphics2D g) {
        for (Meteor meteor : meteors) {
            AffineTransform old = g.getTransform();
            g.translate(meteor.x, meteor.y);
            g.rotate(meteor.rotation);
            if (meteor.image != null) {
                int size = meteor.radius * 2 + 18;
                g.drawImage(meteor.image, -size / 2, -size / 2, size, size, null);
            } else {
                Path2D rock = new Path2D.Double();
                for (int i = 0; i < meteor.points.length; i++) {
                    Point point = meteor.points[i];
                    if (i == 0) rock.moveTo(point.x, point.y);
                    else rock.lineTo(point.x, point.y);
                }
                rock.closePath();
                g.setColor(new Color(127, 99, 84));
                g.fill(rock);
                g.setColor(new Color(222, 187, 142));
                g.setStroke(new BasicStroke(2f));
                g.draw(rock);
            }
            g.setTransform(old);
        }
    }

    private void drawPlanets(Graphics2D g) {
        for (Planet planet : planets) {
            if (planet.image != null) {
                int size = planet.radius * 2;
                g.drawImage(planet.image, (int) planet.x - size / 2, (int) planet.y - size / 2, size, size, null);
            } else {
                g.setColor(new Color(65, 143, 222));
                g.fillOval((int) planet.x - planet.radius, (int) planet.y - planet.radius, planet.radius * 2, planet.radius * 2);
                g.setColor(Color.BLACK);
                g.drawOval((int) planet.x - planet.radius, (int) planet.y - planet.radius, planet.radius * 2, planet.radius * 2);
            }
        }
    }

    private void drawPickups(Graphics2D g) {
        for (Pickup pickup : pickups) {
            BufferedImage pickupImage = pickup.type == PickupType.FUEL ? fuelImage : pickup.type == PickupType.AMMO ? ammoImage : healthPickupImage;
            if (pickupImage != null) {
                int width = pickup.type == PickupType.FUEL ? 54 : pickup.type == PickupType.AMMO ? 26 : 42;
                int height = pickup.type == PickupType.FUEL ? 58 : pickup.type == PickupType.AMMO ? 58 : 42;
                g.drawImage(pickupImage, (int) pickup.x - width / 2, (int) pickup.y - height / 2, width, height, null);
            } else {
                double pulse = Math.sin(pickup.pulse) * 3;
                Shape ring = new Ellipse2D.Double(pickup.x - 17 - pulse, pickup.y - 17 - pulse, 34 + pulse * 2, 34 + pulse * 2);
                g.setColor(new Color(pickup.type.color.getRed(), pickup.type.color.getGreen(), pickup.type.color.getBlue(), 80));
                g.fill(ring);
                g.setColor(pickup.type.color);
                g.setStroke(new BasicStroke(3f));
                g.drawOval((int) pickup.x - 14, (int) pickup.y - 14, 28, 28);
                g.setFont(new Font("Arial", Font.BOLD, 16));
                g.setColor(Color.WHITE);
                String label = pickup.type == PickupType.FUEL ? "F" : pickup.type == PickupType.AMMO ? "A" : "+";
                FontMetrics fm = g.getFontMetrics();
                g.drawString(label, (int) pickup.x - fm.stringWidth(label) / 2, (int) pickup.y + 6);
            }
        }
    }

    private void drawBoostZones(Graphics2D g) {
        for (BoostZone zone : boostZones) {
            if (boostImage != null) {
                double pulse = Math.sin(zone.pulse) * 5;
                g.drawImage(boostImage, (int) (zone.x - 43 - pulse / 2), (int) (zone.y - 28 - pulse / 2), (int) (86 + pulse), (int) (56 + pulse), null);
            } else {
                float alpha = (float) (0.18 + Math.sin(zone.pulse) * 0.05);
                g.setColor(new Color(69, 255, 170, (int) (alpha * 255)));
                g.fillRoundRect((int) (zone.x - zone.width / 2), (int) (zone.y - zone.height / 2), zone.width, zone.height, 24, 24);
                g.setColor(new Color(148, 255, 210, 155));
                g.setStroke(new BasicStroke(2f));
                g.drawRoundRect((int) (zone.x - zone.width / 2), (int) (zone.y - zone.height / 2), zone.width, zone.height, 24, 24);
            }
        }
    }

    private void drawSparks(Graphics2D g) {
        for (Spark spark : sparks) {
            int alpha = (int) clamp(spark.life * 9, 0, 230);
            g.setColor(new Color(spark.color.getRed(), spark.color.getGreen(), spark.color.getBlue(), alpha));
            g.fillOval((int) spark.x - 2, (int) spark.y - 2, 4, 4);
        }
    }

    private void drawHud(Graphics2D g) {
        g.setFont(new Font(HUD_FONT, Font.BOLD, 15));
        drawImageBar(g, 18, 14, 174, 30, fuel / 100.0, fuelBarImage, new Color(82, 214, 126), "Fuel " + fuel);
        drawImageBar(g, 18, 45, 174, 26, ammo / 60.0, ammoBarImage, new Color(89, 201, 255), "Ammo " + ammo);
        drawImageBar(g, 18, 73, 174, 26, health / 100.0, healthBarImage, new Color(255, 91, 91), "Hull " + health);

        g.setFont(new Font(HUD_FONT, Font.BOLD, 15));
        g.setColor(new Color(113, 38, 168));
        g.drawString("Score " + score, WIDTH - 150, 30);
        g.drawString("Best " + highScore, WIDTH - 150, 54);
        g.setFont(new Font("Arial", Font.PLAIN, 13));
        g.setColor(new Color(209, 222, 255));
        g.drawString("Move: W/S or Up/Down   Shoot: Space   Pause: P", 18, HEIGHT - 18);
    }

    private void drawBar(Graphics2D g, int x, int y, int w, int h, double percent, Color color, String label) {
        g.setColor(new Color(20, 27, 48, 210));
        g.fillRoundRect(x, y, w, h, 8, 8);
        g.setColor(color);
        g.fillRoundRect(x, y, (int) (w * clamp(percent, 0, 1)), h, 8, 8);
        g.setColor(new Color(255, 255, 255, 190));
        g.drawRoundRect(x, y, w, h, 8, 8);
        g.setFont(new Font("Arial", Font.BOLD, 12));
        g.drawString(label, x + 7, y + 12);
    }

    private void drawImageBar(Graphics2D g, int x, int y, int w, int h, double percent, BufferedImage image, Color fallbackColor, String label) {
        double clamped = clamp(percent, 0, 1);
        int visibleWidth = (int) Math.round(w * clamped);
        if (visibleWidth > 0) {
            Shape oldClip = g.getClip();
            g.setClip(x, y, visibleWidth, h);
            if (image != null) {
                g.drawImage(image, x, y, w, h, null);
            } else {
                g.setColor(fallbackColor);
                g.fillRoundRect(x, y, w, h, 8, 8);
            }
            g.setClip(oldClip);
        }

        g.setFont(new Font(HUD_FONT, Font.BOLD, 12));
        g.setColor(new Color(113, 38, 168));
        g.drawString(label, x + 8, y + h - 8);
    }

    private void drawCenteredOverlay(Graphics2D g, String title, String subtitle) {
        g.setColor(new Color(3, 6, 16, 180));
        g.fillRect(0, 0, WIDTH, HEIGHT);
        g.setFont(new Font("Arial", Font.BOLD, 42));
        FontMetrics titleMetrics = g.getFontMetrics();
        g.setColor(Color.WHITE);
        g.drawString(title, WIDTH / 2 - titleMetrics.stringWidth(title) / 2, HEIGHT / 2 - 10);
        g.setFont(new Font("Arial", Font.PLAIN, 20));
        FontMetrics subMetrics = g.getFontMetrics();
        g.setColor(new Color(200, 218, 255));
        g.drawString(subtitle, WIDTH / 2 - subMetrics.stringWidth(subtitle) / 2, HEIGHT / 2 + 28);
    }

    private void drawGameOver(Graphics2D g) {
        g.setColor(new Color(255, 255, 255, 205));
        g.fillRect(0, 0, WIDTH, HEIGHT);
        g.setFont(new Font(HUD_FONT, Font.BOLD, 46));
        g.setColor(new Color(113, 38, 168));
        String title = "Score " + score;
        FontMetrics titleMetrics = g.getFontMetrics();
        g.drawString(title, WIDTH / 2 - titleMetrics.stringWidth(title) / 2, HEIGHT / 2 - 18);

        if (tryAgainImage != null) {
            int w = 390;
            int h = 155;
            g.drawImage(tryAgainImage, WIDTH / 2 - w / 2, HEIGHT / 2 + 4, w, h, null);
            g.setFont(new Font(HUD_FONT, Font.BOLD, 22));
            g.setColor(new Color(31, 55, 128));
            String best = Integer.toString(highScore);
            g.drawString(best, WIDTH / 2 - 36, HEIGHT / 2 + 116);
        } else {
            g.setFont(new Font(HUD_FONT, Font.BOLD, 22));
            String retry = "Best " + highScore + "   Press R to retry";
            FontMetrics retryMetrics = g.getFontMetrics();
            g.setColor(new Color(31, 55, 128));
            g.drawString(retry, WIDTH / 2 - retryMetrics.stringWidth(retry) / 2, HEIGHT / 2 + 26);
        }
    }

    private double distance(double x1, double y1, double x2, double y2) {
        return Math.hypot(x1 - x2, y1 - y2);
    }

    private double clamp(double value, double min, double max) {
        return Math.max(min, Math.min(max, value));
    }

    private static class Star {
        double x;
        double y;
        double speed;

        Star(double x, double y, double speed) {
            this.x = x;
            this.y = y;
            this.speed = speed;
        }
    }

    private static class Bullet {
        double x;
        double y;
        double vx;
        double vy;
        int life = 80;

        Bullet(double x, double y, double vx, double vy) {
            this.x = x;
            this.y = y;
            this.vx = vx;
            this.vy = vy;
        }
    }

    private static class EnemyBeam {
        double x;
        double y;
        double vx;
        double vy;
        int life = 95;
        int homingTicks = 24;
        int totalHomingTicks = 24;
        double startingAngle;
        boolean lockedHorizontal = false;
        double curveDirection;
        private static int nextCurveDirection = 1;

        EnemyBeam(double x, double y, double vx, double vy) {
            this.x = x;
            this.y = y;
            this.vx = vx;
            this.vy = vy;
            this.startingAngle = Math.atan2(vy, vx);
            this.curveDirection = nextCurveDirection;
            nextCurveDirection *= -1;
        }

        void steerToward(double targetX, double targetY) {
            if (homingTicks <= 0) {
                lockHorizontal();
                return;
            }
            homingTicks--;
            double speed = Math.hypot(vx, vy);
            double currentAngle = Math.atan2(vy, vx);
            double targetAngle = Math.atan2(targetY - y, targetX - x);
            double progress = (totalHomingTicks - homingTicks) / (double) totalHomingTicks;
            targetAngle += curveDirection * Math.toRadians(16) * Math.sin(progress * Math.PI);
            double maxAngleFromStart = Math.toRadians(48);
            double maxTurnPerFrame = Math.toRadians(4.5);
            double limitedTarget = startingAngle + clampAngle(targetAngle - startingAngle, -maxAngleFromStart, maxAngleFromStart);
            double turn = clampAngle(limitedTarget - currentAngle, -maxTurnPerFrame, maxTurnPerFrame);
            double nextAngle = currentAngle + turn;
            vx = Math.cos(nextAngle) * speed;
            vy = Math.sin(nextAngle) * speed;
            if (homingTicks == 0) {
                lockHorizontal();
            }
        }

        private void lockHorizontal() {
            if (lockedHorizontal) {
                return;
            }
            double speed = Math.hypot(vx, vy);
            vx = -speed;
            vy = 0;
            lockedHorizontal = true;
        }

        private static double clampAngle(double angle, double min, double max) {
            while (angle > Math.PI) angle -= Math.PI * 2;
            while (angle < -Math.PI) angle += Math.PI * 2;
            return Math.max(min, Math.min(max, angle));
        }
    }

    private static class Enemy {
        double x;
        double y;
        double speed;
        double phase;
        int health;
        int fireCooldown;

        Enemy(double x, double y, int wave) {
            this.x = x;
            this.y = y;
            this.speed = 4.0 + wave * 0.36;
            this.phase = Math.random() * Math.PI * 2;
            this.health = 20;
            this.fireCooldown = 8 + (int) (Math.random() * 14);
        }
    }

    private class Meteor {
        double x;
        double y;
        double speed;
        double drift;
        double rotation;
        double spin;
        int radius;
        int health;
        Point[] points;
        BufferedImage image;

        Meteor(double x, double y, int radius, int wave) {
            this.x = x;
            this.y = y;
            this.radius = radius;
            this.speed = 12.8 + random.nextDouble() * 19.2 + wave * 0.4;
            this.drift = random.nextDouble() * 3.6 - 1.8;
            this.spin = random.nextDouble() * 0.05 - 0.025;
            this.health = radius + 12;
            this.points = createRockPoints(radius);
            this.image = chooseMeteorImage();
        }

        private Point[] createRockPoints(int radius) {
            Point[] result = new Point[10];
            for (int i = 0; i < result.length; i++) {
                double angle = i * Math.PI * 2 / result.length;
                double r = radius * (0.72 + random.nextDouble() * 0.38);
                result[i] = new Point((int) (Math.cos(angle) * r), (int) (Math.sin(angle) * r));
            }
            return result;
        }
    }

    private BufferedImage chooseMeteorImage() {
        if (meteorImages == null || meteorImages.length == 0) {
            return null;
        }
        for (int i = 0; i < meteorImages.length; i++) {
            BufferedImage image = meteorImages[random.nextInt(meteorImages.length)];
            if (image != null) {
                return image;
            }
        }
        return null;
    }

    private BufferedImage choosePlanetImage() {
        if (planetImages == null || planetImages.length == 0) {
            return null;
        }
        for (int i = 0; i < planetImages.length; i++) {
            BufferedImage image = planetImages[random.nextInt(planetImages.length)];
            if (image != null) {
                return image;
            }
        }
        return null;
    }

    private static class Planet {
        double x;
        double y;
        double speed = 0.7;
        int radius;
        BufferedImage image;

        Planet(double x, double y, int radius, BufferedImage image) {
            this.x = x;
            this.y = y;
            this.radius = radius;
            this.image = image;
        }
    }

    private static class Pickup {
        double x;
        double y;
        double speed = 4.2;
        double pulse = 0;
        PickupType type;

        Pickup(double x, double y, PickupType type) {
            this.x = x;
            this.y = y;
            this.type = type;
        }
    }

    private enum PickupType {
        FUEL(new Color(83, 232, 129)),
        AMMO(new Color(83, 203, 255)),
        HEALTH(new Color(255, 80, 118));

        final Color color;

        PickupType(Color color) {
            this.color = color;
        }
    }

    private static class BoostZone {
        double x;
        double y;
        int width = 118;
        int height = 76;
        double pulse = 0;
        boolean used = false;

        BoostZone(double x, double y) {
            this.x = x;
            this.y = y;
        }
    }

    private static class Spark {
        double x;
        double y;
        double vx;
        double vy;
        Color color;
        int life;

        Spark(double x, double y, double vx, double vy, Color color, int life) {
            this.x = x;
            this.y = y;
            this.vx = vx;
            this.vy = vy;
            this.color = color;
            this.life = life;
        }
    }
}
