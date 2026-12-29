package si.um.feri.vaupot.prosojnost;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Input;
import com.badlogic.gdx.InputAdapter;
import com.badlogic.gdx.InputMultiplexer;
import com.badlogic.gdx.InputProcessor;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.graphics.OrthographicCamera;
import com.badlogic.gdx.graphics.PerspectiveCamera;
import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.VertexAttributes.Usage;
import com.badlogic.gdx.graphics.g2d.BitmapFont;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.graphics.g2d.TextureRegion;
import com.badlogic.gdx.graphics.g3d.Environment;
import com.badlogic.gdx.graphics.g3d.Material;
import com.badlogic.gdx.graphics.g3d.Model;
import com.badlogic.gdx.graphics.g3d.ModelBatch;
import com.badlogic.gdx.graphics.g3d.ModelInstance;
import com.badlogic.gdx.graphics.g3d.attributes.BlendingAttribute;
import com.badlogic.gdx.graphics.g3d.attributes.ColorAttribute;
import com.badlogic.gdx.graphics.g3d.attributes.DepthTestAttribute;
import com.badlogic.gdx.graphics.g3d.environment.DirectionalLight;
import com.badlogic.gdx.graphics.g3d.utils.CameraInputController;
import com.badlogic.gdx.graphics.g3d.utils.ModelBuilder;
import com.badlogic.gdx.math.Intersector;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Plane;
import com.badlogic.gdx.math.Vector2;
import com.badlogic.gdx.math.Vector3;
import com.badlogic.gdx.math.collision.BoundingBox;
import com.badlogic.gdx.math.collision.Ray;
import com.badlogic.gdx.scenes.scene2d.Actor;
import com.badlogic.gdx.scenes.scene2d.Stage;
import com.badlogic.gdx.scenes.scene2d.ui.Label;
import com.badlogic.gdx.scenes.scene2d.ui.Table;
import com.badlogic.gdx.scenes.scene2d.ui.TextButton;
import com.badlogic.gdx.scenes.scene2d.utils.ChangeListener;
import com.badlogic.gdx.scenes.scene2d.utils.Drawable;
import com.badlogic.gdx.scenes.scene2d.utils.TextureRegionDrawable;
import com.badlogic.gdx.utils.Align;
import com.badlogic.gdx.utils.Array;
import com.badlogic.gdx.utils.viewport.ScreenViewport;

import java.util.EnumMap;

public class BuildingDemo {

    private static final int GRID_MIN = -6;
    private static final int GRID_MAX = 6; // 12 x 12 celic

    public enum ElementType {
        BLOCK("Blok (1x1)", 0.96f, 1.0f, 0.96f, 1, 1, false, new Color(0.55f, 0.66f, 0.80f, 1f)),
        TOWER("Stolp (1x2.5)", 0.92f, 2.5f, 0.92f, 1, 1, false, new Color(0.78f, 0.64f, 0.45f, 1f)),
        WALL("Zid (2x1.5)", 1.96f, 1.5f, 0.34f, 2, 1, false, new Color(0.68f, 0.70f, 0.74f, 1f)),
        GLASS_WALL("Steklena stena", 1.96f, 1.5f, 0.14f, 2, 1, true, new Color(0.28f, 0.80f, 1.00f, 1f));

        final String label;
        final float width;
        final float height;
        final float depth;
        final int cellsW;
        final int cellsD;
        final boolean transparent;
        final Color color;

        ElementType(String label, float width, float height, float depth,
                    int cellsW, int cellsD, boolean transparent, Color color) {
            this.label = label;
            this.width = width;
            this.height = height;
            this.depth = depth;
            this.cellsW = cellsW;
            this.cellsD = cellsD;
            this.transparent = transparent;
            this.color = color;
        }
    }

    private static class PlacedObject {
        final ElementType type;
        final int gx;
        final int gz;
        final int spanX;
        final int spanZ;
        final ModelInstance instance;
        final BoundingBox bounds;

        PlacedObject(ElementType type, int gx, int gz, int spanX, int spanZ,
                     ModelInstance instance, BoundingBox bounds) {
            this.type = type;
            this.gx = gx;
            this.gz = gz;
            this.spanX = spanX;
            this.spanZ = spanZ;
            this.instance = instance;
            this.bounds = bounds;
        }
    }

    private final BitmapFont hudFont;
    private final Runnable onSwitchToTechView;

    private final PerspectiveCamera camera;
    private final CameraInputController cameraController;
    private final Environment environment;
    private final ModelBatch modelBatch;
    private final SpriteBatch spriteBatch;
    private final OrthographicCamera hudCamera;
    private final Stage uiStage;
    private final InputMultiplexer inputMultiplexer;

    private final Texture whitePixelTexture;
    private final TextureRegionDrawable whiteDrawable;

    private final Model floorModel;
    private final Model gridModel;
    private final Model deleteHighlightModel;
    private final ModelInstance floorInstance;
    private final ModelInstance gridInstance;
    private final ModelInstance deleteHighlightInstance;

    private final EnumMap<ElementType, Model> placedModels = new EnumMap<>(ElementType.class);
    private final EnumMap<ElementType, Model> ghostModels = new EnumMap<>(ElementType.class);
    private final EnumMap<ElementType, ModelInstance> ghostInstances = new EnumMap<>(ElementType.class);
    private final Array<PlacedObject> placedObjects = new Array<>();

    private final Plane groundPlane = new Plane(Vector3.Y, 0f);
    private final Vector3 tempHit = new Vector3();
    private final Vector3 tempCenter = new Vector3();
    private final Vector3 tempDim = new Vector3();
    private final Vector2 tempStageCoords = new Vector2();

    private ElementType selectedType = ElementType.BLOCK;
    private boolean deleteMode = false;
    private int rotationStep = 0; // 0, 1, 2, 3 -> 0°, 90°, 180°, 270°
    private float pulseTime = 0f;

    private boolean hoverVisible = false;
    private boolean placementValid = false;
    private boolean placementOutOfBounds = false;
    private int hoverGx = 0;
    private int hoverGz = 0;
    private PlacedObject hoveredForDelete = null;

    // UI gumbi in slogi
    private TextButton.TextButtonStyle btnNormalStyle;
    private TextButton.TextButtonStyle btnActiveStyle;
    private TextButton.TextButtonStyle btnDangerStyle;
    private TextButton.TextButtonStyle btnDangerActiveStyle;
    private TextButton.TextButtonStyle btnAccentStyle;

    private TextButton placeModeButton;
    private TextButton deleteModeButton;
    private final EnumMap<ElementType, TextButton> elementButtons = new EnumMap<>(ElementType.class);
    private Label countLabel;

    public BuildingDemo(BitmapFont hudFont, Runnable onSwitchToTechView) {
        this.hudFont = hudFont;
        this.onSwitchToTechView = onSwitchToTechView;

        camera = new PerspectiveCamera(55f, Gdx.graphics.getWidth(), Gdx.graphics.getHeight());
        camera.near = 0.1f;
        camera.far = 120f;
        resetCamera();

        cameraController = new CameraInputController(camera);
        cameraController.rotateButton = Input.Buttons.RIGHT;
        cameraController.translateButton = Input.Buttons.MIDDLE;
        cameraController.target.set(0f, 0f, 0f);

        environment = new Environment();
        environment.set(new ColorAttribute(ColorAttribute.AmbientLight, 0.58f, 0.58f, 0.62f, 1f));
        environment.add(new DirectionalLight().set(0.85f, 0.85f, 0.85f, -0.7f, -1.0f, -0.4f));

        modelBatch = new ModelBatch();
        spriteBatch = new SpriteBatch();
        hudCamera = new OrthographicCamera();
        hudCamera.setToOrtho(false, Gdx.graphics.getWidth(), Gdx.graphics.getHeight());

        whitePixelTexture = createWhitePixelTexture();
        whiteDrawable = new TextureRegionDrawable(new TextureRegion(whitePixelTexture));

        ModelBuilder builder = new ModelBuilder();
        long posNorm = Usage.Position | Usage.Normal;

        floorModel = builder.createBox(12f, 0.1f, 12f,
            new Material(ColorAttribute.createDiffuse(new Color(0.18f, 0.20f, 0.24f, 1f))),
            posNorm);
        floorInstance = new ModelInstance(floorModel);
        floorInstance.transform.setToTranslation(0f, -0.05f, 0f);

        gridModel = builder.createLineGrid(12, 12, 1f, 1f,
            new Material(ColorAttribute.createDiffuse(new Color(0.36f, 0.40f, 0.48f, 1f))),
            Usage.Position);
        gridInstance = new ModelInstance(gridModel);
        gridInstance.transform.setToTranslation(0f, 0.01f, 0f);

        Material highlightMat = new Material(
            ColorAttribute.createDiffuse(new Color(1f, 0.18f, 0.18f, 1f)),
            new BlendingAttribute(GL20.GL_SRC_ALPHA, GL20.GL_ONE_MINUS_SRC_ALPHA, 0.45f),
            new DepthTestAttribute(false)
        );
        deleteHighlightModel = builder.createBox(1f, 1f, 1f, highlightMat, posNorm);
        deleteHighlightInstance = new ModelInstance(deleteHighlightModel);

        for (ElementType type : ElementType.values()) {
            Material placedMat;
            if (type.transparent) {
                placedMat = new Material(
                    ColorAttribute.createDiffuse(type.color),
                    new BlendingAttribute(GL20.GL_SRC_ALPHA, GL20.GL_ONE_MINUS_SRC_ALPHA, 0.48f),
                    new DepthTestAttribute(false)
                );
            } else {
                placedMat = new Material(ColorAttribute.createDiffuse(type.color));
            }
            Model placedModel = builder.createBox(type.width, type.height, type.depth, placedMat, posNorm);
            placedModels.put(type, placedModel);

            Material ghostMat = new Material(
                ColorAttribute.createDiffuse(new Color(0.2f, 0.95f, 0.35f, 1f)),
                new BlendingAttribute(GL20.GL_SRC_ALPHA, GL20.GL_ONE_MINUS_SRC_ALPHA, 0.50f),
                new DepthTestAttribute(false)
            );
            Model ghostModel = builder.createBox(type.width, type.height, type.depth, ghostMat, posNorm);
            ghostModels.put(type, ghostModel);
            ghostInstances.put(type, new ModelInstance(ghostModel));
        }

        uiStage = new Stage(new ScreenViewport());
        buildSideMenu();

        inputMultiplexer = new InputMultiplexer();
        inputMultiplexer.addProcessor(uiStage);
        inputMultiplexer.addProcessor(new PreviewInputAdapter());
        inputMultiplexer.addProcessor(cameraController);

        addStarterObjects();
        refreshMenuStyles();
    }

    private void addStarterObjects() {
        placeObjectAt(ElementType.BLOCK, -2, -1, 0);
        placeObjectAt(ElementType.TOWER, 1, -2, 0);
        placeObjectAt(ElementType.GLASS_WALL, -1, 1, 0);
    }

    private Texture createWhitePixelTexture() {
        Pixmap pixmap = new Pixmap(1, 1, Pixmap.Format.RGBA8888);
        pixmap.setColor(Color.WHITE);
        pixmap.fill();
        Texture tex = new Texture(pixmap);
        pixmap.dispose();
        return tex;
    }

    private Drawable tinted(Color color) {
        return whiteDrawable.tint(color);
    }

    private TextButton.TextButtonStyle createButtonStyle(Color up, Color over, Color down) {
        TextButton.TextButtonStyle style = new TextButton.TextButtonStyle();
        style.font = hudFont;
        style.fontColor = Color.WHITE;
        style.up = tinted(up);
        style.over = tinted(over);
        style.down = tinted(down);
        return style;
    }

    private void buildSideMenu() {
        btnNormalStyle = createButtonStyle(
            new Color(0.22f, 0.25f, 0.32f, 0.95f),
            new Color(0.30f, 0.34f, 0.42f, 0.95f),
            new Color(0.16f, 0.18f, 0.24f, 0.95f));

        btnActiveStyle = createButtonStyle(
            new Color(0.16f, 0.58f, 0.34f, 0.98f),
            new Color(0.20f, 0.68f, 0.40f, 0.98f),
            new Color(0.12f, 0.46f, 0.27f, 0.98f));

        btnDangerStyle = createButtonStyle(
            new Color(0.48f, 0.20f, 0.22f, 0.95f),
            new Color(0.62f, 0.26f, 0.28f, 0.95f),
            new Color(0.36f, 0.14f, 0.16f, 0.95f));

        btnDangerActiveStyle = createButtonStyle(
            new Color(0.82f, 0.20f, 0.22f, 0.98f),
            new Color(0.92f, 0.26f, 0.28f, 0.98f),
            new Color(0.68f, 0.15f, 0.17f, 0.98f));

        btnAccentStyle = createButtonStyle(
            new Color(0.24f, 0.42f, 0.68f, 0.95f),
            new Color(0.30f, 0.52f, 0.80f, 0.95f),
            new Color(0.18f, 0.33f, 0.55f, 0.95f));

        Label.LabelStyle sectionStyle = new Label.LabelStyle(hudFont, Color.GOLD);
        Label.LabelStyle infoStyle = new Label.LabelStyle(hudFont, Color.LIGHT_GRAY);

        Table root = new Table();
        root.setFillParent(true);
        root.top().right().pad(12f);

        Table panel = new Table();
        panel.setBackground(tinted(new Color(0.09f, 0.11f, 0.15f, 0.90f)));
        panel.pad(12f);
        panel.defaults().fillX().expandX().padBottom(6f);

        Label modeTitle = new Label("NAČIN DELA", sectionStyle);
        modeTitle.setAlignment(Align.center);
        panel.add(modeTitle).colspan(2).padBottom(8f).row();

        placeModeButton = new TextButton("Postavi", btnActiveStyle);
        placeModeButton.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent event, Actor actor) {
                deleteMode = false;
                refreshMenuStyles();
            }
        });

        deleteModeButton = new TextButton("Briši", btnDangerStyle);
        deleteModeButton.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent event, Actor actor) {
                deleteMode = true;
                refreshMenuStyles();
            }
        });

        panel.add(placeModeButton).height(38f).padRight(4f);
        panel.add(deleteModeButton).height(38f).padLeft(4f).row();

        Label elemTitle = new Label("ELEMENTI", sectionStyle);
        elemTitle.setAlignment(Align.center);
        panel.add(elemTitle).colspan(2).padTop(8f).padBottom(6f).row();

        for (final ElementType type : ElementType.values()) {
            TextButton btn = new TextButton(type.label, btnNormalStyle);
            btn.addListener(new ChangeListener() {
                @Override
                public void changed(ChangeEvent event, Actor actor) {
                    selectedType = type;
                    deleteMode = false;
                    refreshMenuStyles();
                }
            });
            elementButtons.put(type, btn);
            panel.add(btn).colspan(2).height(36f).row();
        }

        Label actionsTitle = new Label("DEJANJA", sectionStyle);
        actionsTitle.setAlignment(Align.center);
        panel.add(actionsTitle).colspan(2).padTop(8f).padBottom(6f).row();

        TextButton rotateBtn = new TextButton("Zavrti 90° [SPACE]", btnNormalStyle);
        rotateBtn.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent event, Actor actor) {
                rotateGhost();
            }
        });
        panel.add(rotateBtn).colspan(2).height(36f).row();

        TextButton clearBtn = new TextButton("Počisti vse", btnDangerStyle);
        clearBtn.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent event, Actor actor) {
                placedObjects.clear();
                hoveredForDelete = null;
                refreshMenuStyles();
            }
        });
        panel.add(clearBtn).colspan(2).height(36f).row();

        TextButton resetCamBtn = new TextButton("Ponastavi kamero [R]", btnNormalStyle);
        resetCamBtn.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent event, Actor actor) {
                resetCamera();
                cameraController.target.set(0f, 0f, 0f);
            }
        });
        panel.add(resetCamBtn).colspan(2).height(36f).row();

        TextButton switchViewBtn = new TextButton("Tehnični preizkus [TAB]", btnAccentStyle);
        switchViewBtn.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent event, Actor actor) {
                onSwitchToTechView.run();
            }
        });
        panel.add(switchViewBtn).colspan(2).height(40f).padTop(8f).row();

        countLabel = new Label("Postavljeno: 0", infoStyle);
        countLabel.setAlignment(Align.center);
        panel.add(countLabel).colspan(2).padTop(4f).padBottom(0f).row();

        root.add(panel).width(260f);
        uiStage.addActor(root);
    }

    private void refreshMenuStyles() {
        placeModeButton.setStyle(deleteMode ? btnNormalStyle : btnActiveStyle);
        deleteModeButton.setStyle(deleteMode ? btnDangerActiveStyle : btnDangerStyle);

        for (ElementType type : ElementType.values()) {
            TextButton btn = elementButtons.get(type);
            boolean isSelected = !deleteMode && type == selectedType;
            btn.setStyle(isSelected ? btnActiveStyle : btnNormalStyle);
        }

        if (countLabel != null) {
            countLabel.setText("Postavljeno: " + placedObjects.size);
        }
    }

    public InputProcessor getInputProcessor() {
        return inputMultiplexer;
    }

    private void resetCamera() {
        camera.position.set(0f, 8.8f, 11.2f);
        camera.up.set(0f, 1f, 0f);
        camera.lookAt(0f, 0f, 0f);
        camera.update();
    }

    private void rotateGhost() {
        rotationStep = (rotationStep + 1) % 4;
    }

    private int getCurrentSpanX(ElementType type, int rotStep) {
        return (rotStep % 2 == 0) ? type.cellsW : type.cellsD;
    }

    private int getCurrentSpanZ(ElementType type, int rotStep) {
        return (rotStep % 2 == 0) ? type.cellsD : type.cellsW;
    }

    private boolean isWithinGrid(int gx, int gz, int spanX, int spanZ) {
        return gx >= GRID_MIN && gx + spanX <= GRID_MAX
            && gz >= GRID_MIN && gz + spanZ <= GRID_MAX;
    }

    private boolean isOccupied(int gx, int gz, int spanX, int spanZ) {
        for (PlacedObject obj : placedObjects) {
            boolean overlapX = gx < obj.gx + obj.spanX && gx + spanX > obj.gx;
            boolean overlapZ = gz < obj.gz + obj.spanZ && gz + spanZ > obj.gz;
            if (overlapX && overlapZ) {
                return true;
            }
        }
        return false;
    }

    private void placeObjectAt(ElementType type, int gx, int gz, int rotStep) {
        int spanX = getCurrentSpanX(type, rotStep);
        int spanZ = getCurrentSpanZ(type, rotStep);
        if (!isWithinGrid(gx, gz, spanX, spanZ) || isOccupied(gx, gz, spanX, spanZ)) {
            return;
        }

        ModelInstance instance = new ModelInstance(placedModels.get(type));
        float cx = gx + spanX * 0.5f;
        float cy = type.height * 0.5f;
        float cz = gz + spanZ * 0.5f;
        instance.transform.setToTranslation(cx, cy, cz).rotate(0f, 1f, 0f, rotStep * 90f);

        BoundingBox bounds = new BoundingBox();
        instance.calculateBoundingBox(bounds);
        bounds.mul(instance.transform);

        placedObjects.add(new PlacedObject(type, gx, gz, spanX, spanZ, instance, bounds));
        refreshMenuStyles();
    }

    private void updateHover(int screenX, int screenY) {
        tempStageCoords.set(screenX, screenY);
        uiStage.screenToStageCoordinates(tempStageCoords);
        if (uiStage.hit(tempStageCoords.x, tempStageCoords.y, true) != null) {
            hoverVisible = false;
            hoveredForDelete = null;
            return;
        }

        Ray ray = camera.getPickRay(screenX, screenY);

        if (deleteMode) {
            hoverVisible = false;
            hoveredForDelete = findClosestObject(ray);
            return;
        }

        hoveredForDelete = null;
        if (Intersector.intersectRayPlane(ray, groundPlane, tempHit)) {
            hoverGx = MathUtils.floor(tempHit.x);
            hoverGz = MathUtils.floor(tempHit.z);
            int spanX = getCurrentSpanX(selectedType, rotationStep);
            int spanZ = getCurrentSpanZ(selectedType, rotationStep);

            // Pokaži predogled, če je kazalec blizu mreže
            boolean nearGrid = hoverGx >= GRID_MIN - 1 && hoverGx <= GRID_MAX
                && hoverGz >= GRID_MIN - 1 && hoverGz <= GRID_MAX;
            hoverVisible = nearGrid;

            placementOutOfBounds = !isWithinGrid(hoverGx, hoverGz, spanX, spanZ);
            placementValid = !placementOutOfBounds && !isOccupied(hoverGx, hoverGz, spanX, spanZ);

            ModelInstance ghost = ghostInstances.get(selectedType);
            float cx = hoverGx + spanX * 0.5f;
            float cy = selectedType.height * 0.5f;
            float cz = hoverGz + spanZ * 0.5f;
            ghost.transform.setToTranslation(cx, cy, cz).rotate(0f, 1f, 0f, rotationStep * 90f);
        } else {
            hoverVisible = false;
        }
    }

    private PlacedObject findClosestObject(Ray ray) {
        PlacedObject closest = null;
        float minDst2 = Float.MAX_VALUE;
        for (PlacedObject obj : placedObjects) {
            if (Intersector.intersectRayBounds(ray, obj.bounds, tempHit)) {
                float dst2 = tempHit.dst2(ray.origin);
                if (dst2 < minDst2) {
                    minDst2 = dst2;
                    closest = obj;
                }
            }
        }
        return closest;
    }

    private void updateGhostAppearance() {
        ModelInstance ghost = ghostInstances.get(selectedType);
        Material mat = ghost.materials.first();
        ColorAttribute colorAttr = (ColorAttribute) mat.get(ColorAttribute.Diffuse);
        BlendingAttribute blendAttr = (BlendingAttribute) mat.get(BlendingAttribute.Type);

        if (placementValid) {
            colorAttr.color.set(0.18f, 0.92f, 0.36f, 1f);
            blendAttr.opacity = 0.45f + 0.08f * MathUtils.sin(pulseTime * 3.0f);
        } else {
            colorAttr.color.set(0.96f, 0.18f, 0.18f, 1f);
            blendAttr.opacity = 0.42f + 0.18f * MathUtils.sin(pulseTime * 7.5f);
        }
    }

    private void updateDeleteHighlight() {
        if (hoveredForDelete == null) {
            return;
        }
        hoveredForDelete.bounds.getCenter(tempCenter);
        hoveredForDelete.bounds.getDimensions(tempDim);
        deleteHighlightInstance.transform
            .setToTranslation(tempCenter)
            .scale(tempDim.x + 0.08f, tempDim.y + 0.08f, tempDim.z + 0.08f);

        BlendingAttribute blendAttr = (BlendingAttribute) deleteHighlightInstance.materials.first()
            .get(BlendingAttribute.Type);
        blendAttr.opacity = 0.35f + 0.15f * MathUtils.sin(pulseTime * 7.0f);
    }

    public void render(float delta) {
        pulseTime += delta;
        cameraController.update();
        updateHover(Gdx.input.getX(), Gdx.input.getY());

        if (hoverVisible && !deleteMode) {
            updateGhostAppearance();
        }
        if (deleteMode && hoveredForDelete != null) {
            updateDeleteHighlight();
        }

        Gdx.gl.glViewport(0, 0, Gdx.graphics.getBackBufferWidth(), Gdx.graphics.getBackBufferHeight());
        Gdx.gl.glClearColor(0.08f, 0.09f, 0.12f, 1f);
        Gdx.gl.glClear(GL20.GL_COLOR_BUFFER_BIT | GL20.GL_DEPTH_BUFFER_BIT);

        modelBatch.begin(camera);
        modelBatch.render(floorInstance, environment);
        modelBatch.render(gridInstance, environment);
        for (PlacedObject obj : placedObjects) {
            modelBatch.render(obj.instance, environment);
        }
        if (hoverVisible && !deleteMode) {
            modelBatch.render(ghostInstances.get(selectedType), environment);
        }
        if (deleteMode && hoveredForDelete != null) {
            modelBatch.render(deleteHighlightInstance, environment);
        }
        modelBatch.end();

        renderHud();

        uiStage.act(delta);
        uiStage.draw();
    }

    private void renderHud() {
        spriteBatch.setProjectionMatrix(hudCamera.combined);
        spriteBatch.begin();

        float x = 16f;
        float y = hudCamera.viewportHeight - 16f;
        float lineStep = 24f;

        hudFont.setColor(Color.GOLD);
        hudFont.draw(spriteBatch, "libGDX 3D - Predogled postavitve (\"Ghost\" Preview)", x, y);
        y -= lineStep * 1.3f;

        hudFont.setColor(deleteMode ? Color.SALMON : Color.LIME);
        hudFont.draw(spriteBatch,
            "Način: " + (deleteMode ? "BRIŠI (klikni na objekt)" : "POSTAVI (" + selectedType.label + ", " + (rotationStep * 90) + "°)"),
            x, y);
        y -= lineStep;

        if (!deleteMode) {
            String statusText;
            if (!hoverVisible) {
                hudFont.setColor(Color.LIGHT_GRAY);
                statusText = "Stanje polja: premakni kazalec nad mrežo";
            } else if (placementValid) {
                hudFont.setColor(Color.LIME);
                statusText = "Stanje polja: PROSTO (veljavna postavitev)";
            } else if (placementOutOfBounds) {
                hudFont.setColor(Color.SALMON);
                statusText = "Stanje polja: IZVEN MREŽE (postavitev ni dovoljena)";
            } else {
                hudFont.setColor(Color.SALMON);
                statusText = "Stanje polja: ZASEDENO (trčenje z objektom)";
            }
            hudFont.draw(spriteBatch, statusText, x, y);
        } else {
            hudFont.setColor(hoveredForDelete != null ? Color.SALMON : Color.LIGHT_GRAY);
            hudFont.draw(spriteBatch,
                hoveredForDelete != null
                    ? "Izbran za brisanje: " + hoveredForDelete.type.label
                    : "Premakni kazalec nad postavljen objekt za brisanje",
                x, y);
        }

        hudFont.setColor(Color.LIGHT_GRAY);
        hudFont.draw(spriteBatch,
            "Levi klik: postavi / briši  |  Desni klik: vrtenje kamere  |  Kolešček: zoom  |  [SPACE]: 90°  |  [TAB]: zamenjaj pogled",
            x, 28f);

        spriteBatch.end();
    }

    public void resize(int width, int height) {
        camera.viewportWidth = width;
        camera.viewportHeight = height;
        camera.update();

        hudCamera.setToOrtho(false, width, height);
        uiStage.getViewport().update(width, height, true);
    }

    public void dispose() {
        modelBatch.dispose();
        spriteBatch.dispose();
        uiStage.dispose();
        whitePixelTexture.dispose();
        floorModel.dispose();
        gridModel.dispose();
        deleteHighlightModel.dispose();
        for (Model m : placedModels.values()) {
            m.dispose();
        }
        for (Model m : ghostModels.values()) {
            m.dispose();
        }
    }

    private class PreviewInputAdapter extends InputAdapter {
        @Override
        public boolean touchDown(int screenX, int screenY, int pointer, int button) {
            if (button != Input.Buttons.LEFT) {
                return false;
            }
            updateHover(screenX, screenY);

            if (deleteMode) {
                if (hoveredForDelete != null) {
                    placedObjects.removeValue(hoveredForDelete, true);
                    hoveredForDelete = null;
                    refreshMenuStyles();
                    return true;
                }
                return false;
            }

            if (hoverVisible && placementValid) {
                placeObjectAt(selectedType, hoverGx, hoverGz, rotationStep);
                return true;
            }
            return false;
        }

        @Override
        public boolean keyDown(int keycode) {
            if (keycode == Input.Keys.SPACE) {
                rotateGhost();
                return true;
            }
            if (keycode == Input.Keys.R) {
                resetCamera();
                cameraController.target.set(0f, 0f, 0f);
                return true;
            }
            return false;
        }
    }
}
