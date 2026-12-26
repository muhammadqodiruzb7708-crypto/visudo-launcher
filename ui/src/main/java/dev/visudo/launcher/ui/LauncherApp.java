package dev.visudo.launcher.ui;

import com.badlogic.gdx.ApplicationAdapter;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Input;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.g2d.BitmapFont;
import com.badlogic.gdx.graphics.g2d.TextureRegion;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Vector3;
import com.badlogic.gdx.scenes.scene2d.Actor;
import com.badlogic.gdx.scenes.scene2d.Group;
import com.badlogic.gdx.scenes.scene2d.InputEvent;
import com.badlogic.gdx.scenes.scene2d.InputListener;
import com.badlogic.gdx.scenes.scene2d.Stage;
import com.badlogic.gdx.scenes.scene2d.Touchable;
import com.badlogic.gdx.scenes.scene2d.actions.Actions;
import com.badlogic.gdx.scenes.scene2d.ui.Image;
import com.badlogic.gdx.scenes.scene2d.ui.Label;
import com.badlogic.gdx.scenes.scene2d.ui.ScrollPane;
import com.badlogic.gdx.scenes.scene2d.ui.Table;
import com.badlogic.gdx.scenes.scene2d.ui.TextButton;
import com.badlogic.gdx.scenes.scene2d.ui.TextField;
import com.badlogic.gdx.scenes.scene2d.utils.ChangeListener;
import com.badlogic.gdx.scenes.scene2d.utils.TextureRegionDrawable;
import com.badlogic.gdx.utils.Align;
import com.badlogic.gdx.utils.viewport.ScreenViewport;
import dev.visudo.launcher.core.Account;
import dev.visudo.launcher.core.Accounts;
import dev.visudo.launcher.core.GameSession;
import dev.visudo.launcher.core.Http;
import dev.visudo.launcher.core.Launcher;
import dev.visudo.launcher.core.Progress;
import dev.visudo.launcher.core.Look;
import dev.visudo.launcher.core.Rooms;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.function.Consumer;

/** The window: the living background, the current screen, and whatever lies on top of it. */
public final class LauncherApp extends ApplicationAdapter {
    final Launcher launcher;
    final Platform platform;
    final Jobs jobs = new Jobs();
    private final float fixedHour;
    private final List<GameSession> games = new ArrayList<>();
    /** Games the player has left that still save their world. */
    private final List<GameSession> left = new ArrayList<>();
    private Scene scene;
    private Sound sound;
    Space space;
    private Glass glass;
    private Stage stage;
    private ScreenViewport viewport;
    private Theme theme;
    private float scale;
    private View view;
    private Table root;
    private Table overlay;
    private Consumer<Table> overlayContent;
    private Runnable overlayBack;
    private Label toast;
    private final List<Table> names = new ArrayList<>();
    /** On the other side of the black hole. */
    private boolean through;
    /** Covers the picture while it changes from one side to the other. */
    private Image shade;
    private float dark;
    private final Vector3 place = new Vector3();
    private float watch;
    private float measured;
    private int frames;
    private boolean warm;
    /** False while another app or the game is in front. */
    private boolean awake = true;
    /** What a friend has sent, until there is a moment to show it. */
    private volatile String gift;
    /** Also at the start: the last time may have ended in the middle. */
    private boolean roomsDue = true;

    /** @param fixedHour hour of the day the scene stays at, or a negative number to follow the clock */
    public LauncherApp(Launcher launcher, Platform platform, float fixedHour) {
        this.launcher = launcher;
        this.platform = platform;
        this.fixedHour = fixedHour;
    }

    @Override
    public void create() {
        scene = new Scene(fixedHour, look(), Gdx.files.absolute(lookFile("sky").toString()));
        space = new Space(scene.sky);
        glass = new Glass();
        viewport = new ScreenViewport();
        stage = new Stage(viewport);
        stage.addListener(new InputListener() {
            @Override
            public boolean keyDown(InputEvent event, int key) {
                if (key == Input.Keys.ESCAPE || key == Input.Keys.BACK) {
                    back();
                    return true;
                }
                return false;
            }

            @Override
            public boolean touchDown(InputEvent event, float x, float y, int pointer, int button) {
                if (overlay == null && event.getTarget() == stage.getRoot()) {
                    float px = x / stage.getWidth() * 2 - 1;
                    float py = y / stage.getHeight() * 2 - 1;
                    touched(through ? space.tap(px, py) : scene.tap(px, py));
                    view.tapped(px, py);
                }
                if (!(event.getTarget() instanceof TextField)) {
                    stage.setKeyboardFocus(null);
                }
                return false;
            }
        });
        Gdx.input.setInputProcessor(stage);
        Gdx.input.setCatchKey(Input.Keys.BACK, true);
        sound = new Sound(platform);
        cry();
        view = new HomeView(this);
        wearSkin();
        jobs.run(() -> launcher.owner().update(false, new Progress()), fresh -> {
            if (fresh) {
                say("Modingiz yangilandi: " + launcher.owner().title(), Theme.GOOD);
            }
        }, message -> { });
    }

    private void touched(Scene.Touched what) {
        switch (what) {
            case PET -> sound().squeak();
            case SWORD -> sound().sword();
            case HOLE -> sound().hole();
            default -> { }
        }
    }

    private Look look() {
        return launcher.settings().look;
    }

    /** The player's own picture or recording for the menu; it need not be there. */
    Path lookFile(String name) {
        return launcher.root().resolve("look").resolve(name);
    }

    /** The menu was given another look. */
    void dress() {
        scene.wear(look(), Gdx.files.absolute(lookFile("sky").toString()));
        cry();
        restyle();
    }

    private void cry() {
        sound.pet(look().pet, lookFile("voice-" + look().pet.name().toLowerCase(java.util.Locale.ROOT)));
    }

    private void restyle() {
        clearStage();
        toast = null;
        theme.dispose();
        theme = new Theme(scale, glass, look());
    }

    Ambience sound() {
        return sound.ambience;
    }

    // --- moving between screens ---

    void open(View next) {
        if (next != view) {
            view.closed();
        }
        view = next;
        if (next.space()) {
            // The hole swallows the field first; see travel().
            scene.dive(!through);
        } else {
            scene.dive(false);
            scene.go(next.shot());
            if (through) {
                through = false;
                dark = 1;
            }
        }
        overlay = null;
        overlayContent = null;
        rebuild();
        root.getColor().a = 0;
        root.addAction(Actions.fadeIn(0.18f));
    }

    /** Something a screen has asked for is there: shows it, unless the player has gone on. */
    void refreshed(View asker) {
        if (view == asker) {
            rebuild();
        }
    }

    View view() {
        return view;
    }

    void home() {
        open(new HomeView(this));
    }

    private void back() {
        if (overlayBack != null) {
            overlayBack.run();
        } else if (overlay == null && !(view instanceof HomeView)) {
            view.back();
        }
    }

    /** Builds the current screen again, keeping an open dialog. */
    void rebuild() {
        // A message on the screen outlives the rebuild.
        Label message = toast != null && toast.getStage() != null ? toast : null;
        clearStage();
        overlay = null;
        shade = new Image(theme.white);
        shade.setFillParent(true);
        shade.setTouchable(Touchable.disabled);
        shade.setVisible(false);
        stage.addActor(shade);
        root = new Table();
        root.setFillParent(true);
        stage.addActor(root);
        if (view.open()) {
            view.build(root);
        } else {
            // Inner screens lie on one pane of glass; the scene stays visible around it.
            Table page = new Table();
            page.setBackground(theme.panel);
            page.pad(14, 20, 16, 12);
            if (view.besideFigure()) {
                root.pad(12, 24, 12, 12).left().add(page).width(Math.min(560, stage.getWidth() * 0.6f)).growY();
            } else {
                root.pad(12).add(page).width(Math.min(1000, stage.getWidth() - 48)).growY();
            }
            view.build(page);
        }
        nameEverybody();
        if (overlayContent != null) {
            showOverlay();
        }
        if (message != null) {
            stage.addActor(message);
        }
    }

    /** Brings the picture through the black hole, and hides the seam. */
    private void travel(float dt) {
        if (view.space() && !through && scene.dive() >= 1) {
            through = true;
            scene.dive(false);
            dark = 1;
        }
        dark = Math.max(0, dark - dt * 1.6f);
        float white = through ? space.fallen() : 0;
        float black = through ? dark : Math.max(dark, MathUtils.clamp((scene.dive() - 0.7f) / 0.3f, 0, 1));
        shade.setVisible(white > 0 || black > 0);
        if (white > 0) {
            shade.setColor(0.93f, 0.95f, 0.98f, white);
        } else {
            shade.setColor(0, 0, 0, black);
        }
    }

    /** Only now, because building a screen can change which worlds are around the sun. The names lie below the screen. */
    private void nameEverybody() {
        names.clear();
        if (view.space()) {
            for (Space.Planet p : space.planets()) {
                names.add(nameTag(p.name(), p.kind() == Space.Kind.EMPTY ? Theme.GOLD : Theme.TEXT));
            }
        } else {
            names.add(nameTag(playerName(), Theme.TEXT));
            names.add(nameTag(look().petName(), Theme.GOLD));
        }
        for (Table name : names) {
            stage.getRoot().addActorAfter(shade, name);
        }
    }

    private Table nameTag(String text, Color color) {
        Table tag = new Table();
        tag.setBackground(theme.tag);
        tag.add(label(text, theme.button, color)).pad(1, 3, 1, 3);
        tag.pack();
        tag.setTouchable(Touchable.disabled);
        tag.setVisible(false);
        return tag;
    }

    /** The name the player has in the game, else the one of the Visudo profile. */
    private String playerName() {
        Account a = launcher.accounts().current();
        if (a != null) {
            return a.name();
        }
        return launcher.visudo().current() != null ? launcher.visudo().current().name() : "O'yinchi";
    }

    /** Keeps the names above the heads while the camera and the figures move. */
    private void placeNames() {
        for (int i = 0; i < names.size(); i++) {
            if (view.space() != through || through && i >= space.planets().size()) {
                place.z = 0;
            } else if (through) {
                space.nameOf(i, place);
            } else {
                scene.nameOf(i == 1, place);
            }
            Table tag = names.get(i);
            tag.setVisible(place.z > 0.02f && (through || look().names));
            tag.getColor().a = place.z;
            tag.setPosition(place.x * stage.getWidth() - tag.getWidth() / 2, place.y * stage.getHeight());
        }
    }

    /** Stage.clear() would also remove our own key and touch listener. */
    private void clearStage() {
        stage.unfocusAll();
        stage.getRoot().clearChildren();
    }

    /**
     * Shows a dialog over everything.
     *
     * @param back what Esc does; null when the dialog must be answered
     */
    void overlay(Runnable back, Consumer<Table> content) {
        closeOverlay();
        overlayContent = content;
        overlayBack = back;
        showOverlay();
    }

    private void showOverlay() {
        overlay = new Table();
        overlay.setFillParent(true);
        overlay.setBackground(theme.veil);
        overlay.setTouchable(Touchable.enabled);
        Table panel = new Table();
        panel.setBackground(theme.panel);
        panel.pad(22, 26, 22, 26);
        overlayContent.accept(panel);
        overlay.add(panel).maxWidth(stage.getWidth() - 40).maxHeight(stage.getHeight() - 40);
        if (platform.touch() && writes(panel)) {
            // The phone's keyboard covers the lower half of the screen.
            overlay.top().padTop(10);
        }
        stage.addActor(overlay);
        overlay.getColor().a = 0;
        overlay.addAction(Actions.fadeIn(0.12f));
    }

    private static boolean writes(Group group) {
        for (Actor a : group.getChildren()) {
            if (a instanceof TextField || a instanceof Group g && writes(g)) {
                return true;
            }
        }
        return false;
    }

    void closeOverlay() {
        if (overlay != null) {
            overlay.remove();
        }
        overlay = null;
        overlayContent = null;
        overlayBack = null;
    }

    // --- small building blocks ---

    Theme theme() {
        return theme;
    }

    /** Pixels of the screen in one unit of length. */
    float pixels() {
        return scale;
    }

    float width() {
        return stage.getWidth();
    }

    float height() {
        return stage.getHeight();
    }

    void scrollFocus(ScrollPane pane) {
        stage.setScrollFocus(pane);
    }

    Label label(String text, BitmapFont font, Color color) {
        return new Label(text, theme.label(font, color));
    }

    Label wrapped(String text, BitmapFont font, Color color) {
        Label l = label(text, font, color);
        l.setWrap(true);
        return l;
    }

    Label shortened(String text, BitmapFont font, Color color) {
        Label l = label(text, font, color);
        l.setEllipsis(true);
        return l;
    }

    TextButton button(String text, TextButton.TextButtonStyle style, Runnable action) {
        TextButton b = new TextButton(text, style);
        b.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent event, Actor actor) {
                sound().tap();
                action.run();
            }
        });
        return b;
    }

    /** One sign as a picture: as text it would stand on a line that the icon font does not really have. */
    Image sign(String sign, BitmapFont font, Color color) {
        BitmapFont.Glyph g = font.getData().getGlyph(sign.charAt(0));
        float k = font.getScaleX();
        TextureRegionDrawable d = new TextureRegionDrawable(new TextureRegion(font.getRegion(g.page).getTexture(), g.u, g.v2, g.u2, g.v));
        d.setMinWidth(g.width * k);
        d.setMinHeight(g.height * k);
        Image image = new Image(d);
        image.setColor(color);
        image.setTouchable(Touchable.disabled);
        return image;
    }

    /** A button with a sign before its text. */
    TextButton iconButton(String sign, String text, TextButton.TextButtonStyle style, Runnable action) {
        TextButton b = button(text, style, action);
        b.clearChildren();
        b.add(sign(sign, theme.icon, style.fontColor)).padRight(text.isEmpty() ? 0 : 9);
        if (!text.isEmpty()) {
            b.add(b.getLabel());
        }
        return b;
    }

    /** A square button with a big sign above its text. */
    TextButton tile(String sign, String text, Runnable action) {
        TextButton b = button(text, theme.normal, action);
        b.clearChildren();
        b.add(sign(sign, theme.iconBig, Theme.ACCENT)).padBottom(8).row();
        b.add(b.getLabel());
        return b;
    }

    /** Top line of an inner screen: back, title, and room for more on the right. */
    Table header(Table to, String title) {
        Table line = new Table();
        line.add(iconButton(Icons.BACK, "", theme.normal, this::home)).size(46, 42).padRight(14);
        line.add(label(title, theme.title, Theme.TEXT)).left();
        line.add().growX();
        to.add(line).growX().padBottom(12).row();
        return line;
    }

    ScrollPane scroll(Table list) {
        ScrollPane pane = new ScrollPane(list, theme.scroll);
        pane.setFadeScrollBars(false);
        pane.setScrollingDisabled(true, false);
        pane.setOverscroll(false, false);
        pane.addListener(new InputListener() {
            @Override
            public void enter(InputEvent event, float x, float y, int pointer, Actor from) {
                scrollFocus(pane);
            }
        });
        return pane;
    }

    /** A short message at the bottom that goes away by itself. */
    void say(String text, Color color) {
        if (toast != null) {
            toast.remove();
        }
        Label l = label(text, theme.body, color);
        Label.LabelStyle style = new Label.LabelStyle(l.getStyle());
        style.background = theme.chip;
        l.setStyle(style);
        l.setWrap(true);
        l.setAlignment(Align.center);
        l.setTouchable(Touchable.disabled);
        float w = Math.min(width() - 60, l.getStyle().font.getData().getGlyph('n').xadvance * l.getStyle().font.getScaleX() * text.length() + 60);
        l.setWidth(w);
        l.setHeight(l.getPrefHeight());
        l.setPosition((width() - w) / 2, 48);
        l.getColor().a = 0;
        l.addAction(Actions.sequence(Actions.fadeIn(0.15f), Actions.delay(4.5f), Actions.fadeOut(0.5f), Actions.removeActor()));
        stage.addActor(l);
        toast = l;
    }

    void fail(String message) {
        Dialogs.message(this, "Bo'lmadi", message);
    }

    /** A text that came from another app: a set of mods from a friend. */
    public void received(String text) {
        gift = text;
    }

    private void unwrap() {
        String text = gift;
        if (Accounts.isAnswer(text)) {
            gift = null;
            Dialogs.signedIn(this, () -> launcher.accounts().returned(text));
        } else if (Rooms.isIn(text) && overlay == null && !(view instanceof FlightView)) {
            gift = null;
            RoomsView rooms = new RoomsView(this);
            open(rooms);
            rooms.take(text);
        } else if (text != null && overlay == null && !(view instanceof FlightView)) {
            gift = null;
            ContentView mods = new ContentView(this);
            open(mods);
            mods.take(text);
        }
    }

    /** The world of a room that was played here goes back to the others, as soon as nothing else is on the screen. */
    private void tidyRooms() {
        if (!roomsDue || overlay != null || view instanceof FlightView) {
            return;
        }
        roomsDue = false;
        jobs.run(launcher::roomsWait, wait -> {
            if (wait) {
                Dialogs.busy(this, "Xona saqlanmoqda", p -> {
                    launcher.saveRooms(p);
                    return null;
                }, x -> {
                    String notice = launcher.takeNotice();
                    say(notice != null ? notice : "Xona saqlandi. Do'stlaringiz davom ettira oladi.", notice != null ? Theme.GOLD : Theme.GOOD);
                });
            }
        }, message -> { });
    }

    // --- games ---

    void started(GameSession session) {
        games.add(session);
        String notice = launcher.takeNotice();
        if (notice != null) {
            say(notice, Theme.GOLD);
        }
    }

    private void watchGames(float dt) {
        for (GameSession g : games) {
            if (g.leaving() && !left.contains(g)) {
                // Back at once; the world is saved behind the menu.
                left.add(g);
                platform.front();
                if (overlay == null) {
                    open(view.fresh());
                }
            }
        }
        watch += dt;
        if (watch < 1) {
            return;
        }
        watch = 0;
        String code = launcher.takeCode();
        if (code != null) {
            say("Olamingiz do'stlarga ochildi. Kod: " + code, Theme.GOOD);
        }
        for (Iterator<GameSession> it = games.iterator(); it.hasNext(); ) {
            GameSession g = it.next();
            if (!g.running()) {
                it.remove();
                roomsDue = true;
                boolean already = left.remove(g);
                if (!already) {
                    platform.front();
                }
                if (g.problem() != null) {
                    Dialogs.crashed(this, g);
                    if (view.space()) {
                        View before = view.fresh();
                        Runnable back = overlayBack;
                        Consumer<Table> content = overlayContent;
                        open(before);
                        overlay(back, content);
                    }
                } else if (overlay == null && !already) {
                    open(view.fresh());
                }
            }
        }
    }

    /** Music as long as the menu is what the player sees; the game has its own. */
    private void sing() {
        FlightView flight = view instanceof FlightView f ? f : null;
        // On the way down the last chord is still heard while the clouds close.
        boolean playing = flight != null ? flight.landing() && space.fallen() >= 1 : games.size() > left.size();
        sound.loud(awake && !playing ? launcher.settings().sound / 100f : 0);
        // The other side has a sound of its own only once we are there.
        Ambience now = sound();
        now.place(view.space() && !through ? Ambience.Place.HOME : view.place());
        now.motion(through ? 0 : scene.dive(), flight == null ? 0 : flight.way());
        now.night(scene.night());
        Space.Planet planet = through && flight == null ? space.near() : null;
        now.planet(planet == null ? null : planet.kind(), planet == null ? 0 : planet.seed());
    }

    /** Dresses the figure in the player's skin: the one from Visudo, else the one of the Minecraft account. */
    void wearSkin() {
        Account a = launcher.accounts().current();
        Path own = launcher.visudo().skin();
        if (own != null) {
            boolean slim = launcher.visudo().current().slim();
            jobs.run(() -> {
                byte[] picture = Files.readAllBytes(own);
                if (picture.length > 24 && picture[23] == 32) {
                    // Chosen before 0.10.0, when CustomSkinLoader did the rest.
                    picture = SkinPicture.ready(picture);
                    launcher.visudo().wear(picture, slim);
                }
                return picture;
            }, bytes -> dress(bytes, slim), message -> { });
        } else if (a == null) {
            scene.avatar.dress(DefaultSkin.draw(), false);
        } else if (a.skinUrl() != null) {
            jobs.run(() -> Http.getBytes(a.skinUrl()), bytes -> dress(bytes, a.slim()), message -> { });
        }
    }

    private void dress(byte[] picture, boolean slim) {
        try {
            scene.avatar.dress(new Pixmap(picture, 0, picture.length), slim);
        } catch (RuntimeException e) {
            Gdx.app.error("visudo", "skin", e);
        }
    }

    public void filesDropped(String[] files) {
        List<Path> paths = new ArrayList<>();
        for (String f : files) {
            paths.add(Path.of(f));
        }
        Gdx.app.postRunnable(() -> view.filesDropped(paths));
    }

    // --- frame ---

    @Override
    public void resize(int width, int height) {
        if (width == 0 || height == 0) {
            return;
        }
        // A finger needs more room than a mouse pointer.
        float wanted = Math.max(0.6f, platform.touch() ? Math.min(width / 900f, height / 530f) : Math.min(width / 1080f, height / 640f));
        wanted = Math.round(wanted * 20) / 20f;
        boolean restyle = theme == null || wanted != scale;
        if (restyle) {
            if (theme != null) {
                clearStage();
                toast = null;
                theme.dispose();
            }
            scale = wanted;
            theme = new Theme(scale, glass, look());
            viewport.setUnitsPerPixel(1 / scale);
        }
        viewport.update(width, height, true);
        glass.measure(stage.getWidth(), stage.getHeight(), 1 / scale);
        rebuild();
    }

    /**
     * Keeps the menu smooth on slow phones: when it cannot hold about 40 pictures a second for a while, the scene first
     * goes without the far grass, then is drawn a little coarser. The text above it stays sharp.
     */
    private void ease(float dt) {
        measured += dt;
        frames++;
        if (measured < 3) {
            return;
        }
        // The first seconds, while everything is loaded, say nothing.
        if (warm && frames / measured < 40) {
            if (scene.rich()) {
                scene.rich(false);
            } else {
                glass.coarse();
            }
        }
        warm = true;
        measured = 0;
        frames = 0;
    }

    @Override
    public void render() {
        ease(Gdx.graphics.getDeltaTime());
        float dt = Math.min(0.1f, Gdx.graphics.getDeltaTime());
        int w = Gdx.graphics.getWidth();
        int h = Gdx.graphics.getHeight();
        if (w == 0 || h == 0) {
            return;
        }
        float x = Gdx.input.getX() * 2f / w - 1;
        float y = 1 - Gdx.input.getY() * 2f / h;
        if (through) {
            space.update(dt, x, y);
        } else {
            scene.update(dt, x, y);
        }
        glass.behind(through ? space : scene, Gdx.graphics.getBackBufferWidth(), Gdx.graphics.getBackBufferHeight());
        watchGames(dt);
        unwrap();
        tidyRooms();
        sing();
        view.frame(dt);
        travel(dt);
        placeNames();
        stage.act(dt);
        stage.draw();
    }

    @Override
    public void pause() {
        awake = false;
        sound.loud(0);
    }

    @Override
    public void resume() {
        awake = true;
    }

    @Override
    public void dispose() {
        sound.dispose();
        stage.dispose();
        scene.dispose();
        space.dispose();
        glass.dispose();
        theme.dispose();
    }
}
