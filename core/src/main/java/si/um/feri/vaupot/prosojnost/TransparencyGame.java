package si.um.feri.vaupot.prosojnost;

import com.badlogic.gdx.ApplicationAdapter;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Input;
import com.badlogic.gdx.files.FileHandle;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.graphics.OrthographicCamera;
import com.badlogic.gdx.graphics.PerspectiveCamera;
import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.VertexAttributes.Usage;
import com.badlogic.gdx.graphics.g2d.BitmapFont;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.graphics.g2d.freetype.FreeTypeFontGenerator;
import com.badlogic.gdx.graphics.g2d.freetype.FreeTypeFontGenerator.FreeTypeFontParameter;
import com.badlogic.gdx.graphics.g3d.Environment;
import com.badlogic.gdx.graphics.g3d.Material;
import com.badlogic.gdx.graphics.g3d.Model;
import com.badlogic.gdx.graphics.g3d.ModelBatch;
import com.badlogic.gdx.graphics.g3d.ModelInstance;
import com.badlogic.gdx.graphics.g3d.attributes.BlendingAttribute;
import com.badlogic.gdx.graphics.g3d.attributes.ColorAttribute;
import com.badlogic.gdx.graphics.g3d.attributes.DepthTestAttribute;
import com.badlogic.gdx.graphics.g3d.attributes.FloatAttribute;
import com.badlogic.gdx.graphics.g3d.attributes.TextureAttribute;
import com.badlogic.gdx.graphics.g3d.environment.DirectionalLight;
import com.badlogic.gdx.graphics.g3d.utils.CameraInputController;
import com.badlogic.gdx.graphics.g3d.utils.ModelBuilder;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.utils.Array;

public class TransparencyGame extends ApplicationAdapter {

    private PerspectiveCamera camera;
    private CameraInputController cameraController;
    private Environment environment;

    private ModelBatch defaultBatch;
    private ModelBatch noSortBatch;

    private SpriteBatch spriteBatch;
    private OrthographicCamera hudCamera;
    private BitmapFont hudFont;

    private final Array<Model> models = new Array<>();
    private final Array<ModelInstance> allInstances = new Array<>();
    private final Array<ModelInstance> transparentInstances = new Array<>();
    private ModelInstance patternInstance;
    private Texture patternTexture;

    // Stanja 4 interaktivnih preklopov
    private boolean useDefaultSorter = true;
    private boolean writeDepthMask = false;
    private boolean useAdditiveBlending = false;
    private boolean useAlphaTest = false;
    private float opacity = 0.55f;
    private BuildingDemo BuildingDemo;
    private boolean showBuildingPreview = false;

    @Override
    public void create() {
        camera = new PerspectiveCamera(60f, Gdx.graphics.getWidth(), Gdx.graphics.getHeight());
        camera.near = 0.1f;
        camera.far = 100f;
        resetCamera();

        cameraController = new CameraInputController(camera);
        cameraController.target.set(0f, 1.2f, 0f);
        Gdx.input.setInputProcessor(cameraController);

        environment = new Environment();
        environment.set(new ColorAttribute(ColorAttribute.AmbientLight, 0.55f, 0.55f, 0.55f, 1f));
        environment.add(new DirectionalLight().set(0.85f, 0.85f, 0.85f, -0.8f, -1.0f, -0.4f));

        defaultBatch = new ModelBatch();
        noSortBatch = new ModelBatch(new NoOpRenderableSorter());

        spriteBatch = new SpriteBatch();
        hudCamera = new OrthographicCamera();
        hudCamera.setToOrtho(false, Gdx.graphics.getWidth(), Gdx.graphics.getHeight());
        hudFont = createHudFont();

        buildScene();
        applyMaterialSettings();
        BuildingDemo = new BuildingDemo(hudFont, this::toggleViewMode);
    }

    private void buildScene() {
        ModelBuilder builder = new ModelBuilder();
        long posNorm = Usage.Position | Usage.Normal;

        // 1. Neprosojna podlaga in referenčna mreža
        Model floorModel = builder.createBox(14f, 0.1f, 10f,
            new Material(ColorAttribute.createDiffuse(new Color(0.20f, 0.22f, 0.26f, 1f))),
            posNorm);
        models.add(floorModel);
        ModelInstance floor = new ModelInstance(floorModel);
        floor.transform.setToTranslation(0f, -0.05f, 0f);
        allInstances.add(floor);

        Model gridModel = builder.createLineGrid(14, 10, 1f, 1f,
            new Material(ColorAttribute.createDiffuse(new Color(0.35f, 0.38f, 0.44f, 1f))),
            Usage.Position);
        models.add(gridModel);
        ModelInstance grid = new ModelInstance(gridModel);
        grid.transform.setToTranslation(0f, 0.01f, 0f);
        allInstances.add(grid);

        // Neprosojen referenčni steber za sredinskimi ploščami
        Model pillarModel = builder.createBox(1.2f, 2.8f, 1.2f,
            new Material(ColorAttribute.createDiffuse(new Color(0.78f, 0.78f, 0.82f, 1f))),
            posNorm);
        models.add(pillarModel);
        ModelInstance pillar = new ModelInstance(pillarModel);
        pillar.transform.setToTranslation(0f, 1.4f, -3.4f);
        allInstances.add(pillar);

        // Neprosojna rumena kocka za levo vzorčno ploščo (AlphaTest primerjava)
        Model yellowBoxModel = builder.createBox(1.1f, 1.1f, 1.1f,
            new Material(ColorAttribute.createDiffuse(Color.GOLD)),
            posNorm);
        models.add(yellowBoxModel);
        ModelInstance yellowBox = new ModelInstance(yellowBoxModel);
        yellowBox.transform.setToTranslation(-4.0f, 1.1f, -1.5f);
        allInstances.add(yellowBox);

        // 2. SREDINA: 3 vzporedne polprosojne plošče (namenoma dodane od spredaj nazaj!)
        // Če je razvrščanje izklopljeno (tipka 1), se rdeča izriše prva in modra zadnja čez njo.
        addTransparentPanel(builder, new Color(0.95f, 0.20f, 0.20f, 1f), 0.0f, 1.25f, 2.0f, 0f);
        addTransparentPanel(builder, new Color(0.20f, 0.90f, 0.30f, 1f), 0.0f, 1.25f, 0.0f, 0f);
        addTransparentPanel(builder, new Color(0.20f, 0.45f, 1.00f, 1f), 0.0f, 1.25f, -1.8f, 0f);

        // 3. DESNO: 2 presekajoči se polprosojni plošči (križ) za prikaz omejitve razvrščanja po objektih
        addTransparentPanel(builder, new Color(1.00f, 0.55f, 0.10f, 1f), 4.0f, 1.25f, 0.0f, 0f);
        addTransparentPanel(builder, new Color(0.10f, 0.85f, 0.95f, 1f), 4.0f, 1.25f, 0.0f, 90f);

        // 4. LEVO: Plošča s proceduralno teksturo (mehki robovi + prosojna luknja) za AlphaTest
        patternTexture = createPatternTexture();
        Material patternMaterial = new Material(
            TextureAttribute.createDiffuse(patternTexture),
            new BlendingAttribute(GL20.GL_SRC_ALPHA, GL20.GL_ONE_MINUS_SRC_ALPHA, opacity),
            new DepthTestAttribute(writeDepthMask)
        );
        Model patternModel = builder.createBox(2.4f, 2.2f, 0.08f, patternMaterial,
            Usage.Position | Usage.Normal | Usage.TextureCoordinates);
        models.add(patternModel);
        patternInstance = new ModelInstance(patternModel);
        patternInstance.transform.setToTranslation(-4.0f, 1.25f, 0.6f);
        allInstances.add(patternInstance);
    }

    private void addTransparentPanel(ModelBuilder builder, Color color,
                                     float x, float y, float z, float rotationY) {
        Material mat = new Material(
            ColorAttribute.createDiffuse(color),
            new BlendingAttribute(GL20.GL_SRC_ALPHA, GL20.GL_ONE_MINUS_SRC_ALPHA, opacity),
            new DepthTestAttribute(writeDepthMask)
        );
        Model model = builder.createBox(2.4f, 2.2f, 0.08f, mat, Usage.Position | Usage.Normal);
        models.add(model);

        ModelInstance instance = new ModelInstance(model);
        instance.transform.setToTranslation(x, y, z).rotate(0f, 1f, 0f, rotationY);
        allInstances.add(instance);
        transparentInstances.add(instance);
    }

    private Texture createPatternTexture() {
        int size = 256;
        Pixmap pixmap = new Pixmap(size, size, Pixmap.Format.RGBA8888);
        pixmap.setBlending(Pixmap.Blending.None);

        for (int y = 0; y < size; y++) {
            float v = y / (float) (size - 1);
            for (int x = 0; x < size; x++) {
                float u = x / (float) (size - 1);
                float dist = (float) Math.hypot(u - 0.5f, v - 0.5f);

                float alpha;
                if (u < 0.07f || u > 0.93f || v < 0.07f || v > 0.93f) {
                    alpha = 1.0f; // poln rob
                } else if (dist < 0.16f) {
                    alpha = 0.0f; // popolnoma prosojna odprtina v sredini
                } else if (dist < 0.42f) {
                    alpha = MathUtils.clamp((dist - 0.16f) / 0.26f, 0f, 1f); // mehak alfa prehod
                } else {
                    alpha = 0.78f; // polprosojna obroba
                }

                int rgba = Color.rgba8888(0.65f, 0.30f, 0.95f, alpha);
                pixmap.drawPixel(x, y, rgba);
            }
        }

        Texture tex = new Texture(pixmap);
        tex.setFilter(Texture.TextureFilter.Linear, Texture.TextureFilter.Linear);
        pixmap.dispose();
        return tex;
    }

    private BitmapFont createHudFont() {
        FileHandle fontFile = Gdx.files.internal("fonts/font.ttf");
        if (fontFile.exists()) {
            FreeTypeFontGenerator generator = new FreeTypeFontGenerator(fontFile);
            FreeTypeFontParameter param = new FreeTypeFontParameter();
            param.size = 18;
            param.color = Color.WHITE;
            param.borderWidth = 1.5f;
            param.borderColor = Color.BLACK;
            param.characters = FreeTypeFontGenerator.DEFAULT_CHARS + "čšžČŠŽćđĆĐ";
            BitmapFont font = generator.generateFont(param);
            generator.dispose();
            return font;
        }
        BitmapFont fallback = new BitmapFont();
        fallback.getData().setScale(1.1f);
        return fallback;
    }

    private void applyMaterialSettings() {
        int destFunc = useAdditiveBlending ? GL20.GL_ONE : GL20.GL_ONE_MINUS_SRC_ALPHA;

        for (ModelInstance instance : transparentInstances) {
            Material mat = instance.materials.first();
            BlendingAttribute blend = (BlendingAttribute) mat.get(BlendingAttribute.Type);
            blend.blended = true;
            blend.sourceFunction = GL20.GL_SRC_ALPHA;
            blend.destFunction = destFunc;
            blend.opacity = opacity;

            DepthTestAttribute depth = (DepthTestAttribute) mat.get(DepthTestAttribute.Type);
            depth.depthMask = writeDepthMask;
        }

        // Posebnost libGDX DefaultShader: BlendingAttribute mora ostati prisoten na materialu,
        // da se v senčniku vklopi alphaTestFlag; z blended = false pa izklopimo mešanje in razvrščanje.
        Material patternMat = patternInstance.materials.first();
        BlendingAttribute patternBlend = (BlendingAttribute) patternMat.get(BlendingAttribute.Type);
        DepthTestAttribute patternDepth = (DepthTestAttribute) patternMat.get(DepthTestAttribute.Type);

        if (useAlphaTest) {
            patternBlend.blended = false;
            patternBlend.opacity = 1.0f;
            patternMat.set(FloatAttribute.createAlphaTest(0.5f));
            patternDepth.depthMask = true;
        } else {
            patternBlend.blended = true;
            patternBlend.sourceFunction = GL20.GL_SRC_ALPHA;
            patternBlend.destFunction = destFunc;
            patternBlend.opacity = opacity;
            patternMat.remove(FloatAttribute.AlphaTest);
            patternDepth.depthMask = writeDepthMask;
        }
    }

    private void handleInput() {
        boolean changed = false;

        if (Gdx.input.isKeyJustPressed(Input.Keys.NUM_1)) {
            useDefaultSorter = !useDefaultSorter;
        }
        if (Gdx.input.isKeyJustPressed(Input.Keys.NUM_2)) {
            writeDepthMask = !writeDepthMask;
            changed = true;
        }
        if (Gdx.input.isKeyJustPressed(Input.Keys.NUM_3)) {
            useAdditiveBlending = !useAdditiveBlending;
            changed = true;
        }
        if (Gdx.input.isKeyJustPressed(Input.Keys.NUM_4)) {
            useAlphaTest = !useAlphaTest;
            changed = true;
        }
        if (Gdx.input.isKeyJustPressed(Input.Keys.Q)) {
            opacity = MathUtils.clamp(opacity - 0.1f, 0.1f, 1.0f);
            changed = true;
        }
        if (Gdx.input.isKeyJustPressed(Input.Keys.E)) {
            opacity = MathUtils.clamp(opacity + 0.1f, 0.1f, 1.0f);
            changed = true;
        }
        if (Gdx.input.isKeyJustPressed(Input.Keys.R)) {
            useDefaultSorter = true;
            writeDepthMask = false;
            useAdditiveBlending = false;
            useAlphaTest = false;
            opacity = 0.55f;
            resetCamera();
            cameraController.target.set(0f, 1.2f, 0f);
            changed = true;
        }
        if (Gdx.input.isKeyJustPressed(Input.Keys.ESCAPE)) {
            Gdx.app.exit();
        }

        if (changed) {
            applyMaterialSettings();
        }
    }

    private void resetCamera() {
        camera.position.set(0f, 3.3f, 9.8f);
        camera.up.set(0f, 1f, 0f);
        camera.lookAt(0f, 1.2f, 0f);
        camera.update();
    }

    @Override
    public void render() {
        if (Gdx.input.isKeyJustPressed(Input.Keys.TAB)) {
            toggleViewMode();
        }
        if (Gdx.input.isKeyJustPressed(Input.Keys.ESCAPE)) {
            Gdx.app.exit();
        }
        if (showBuildingPreview) {
            BuildingDemo.render(Gdx.graphics.getDeltaTime());
            return;
        }
        handleInput();
        cameraController.update();

        Gdx.gl.glViewport(0, 0, Gdx.graphics.getBackBufferWidth(), Gdx.graphics.getBackBufferHeight());
        Gdx.gl.glClearColor(0.08f, 0.09f, 0.12f, 1f);
        Gdx.gl.glClear(GL20.GL_COLOR_BUFFER_BIT | GL20.GL_DEPTH_BUFFER_BIT);

        ModelBatch activeBatch = useDefaultSorter ? defaultBatch : noSortBatch;
        activeBatch.begin(camera);
        activeBatch.render(allInstances, environment);
        activeBatch.end();

        renderHud();
    }

    private void renderHud() {
        spriteBatch.setProjectionMatrix(hudCamera.combined);
        spriteBatch.begin();

        float x = 16f;
        float y = hudCamera.viewportHeight - 16f;
        float lineStep = 24f;

        hudFont.setColor(Color.GOLD);
        hudFont.draw(spriteBatch, "libGDX 3D - Prosojnost in vrstni red izrisa", x, y);
        y -= lineStep * 1.3f;

        hudFont.setColor(useDefaultSorter ? Color.LIME : Color.SALMON);
        hudFont.draw(spriteBatch,
            "[1] Razvrščanje (Sorter): " + (useDefaultSorter ? "DefaultRenderableSorter (VKL.)" : "Brez razvrščanja (IZKL.)"),
            x, y);
        y -= lineStep;

        hudFont.setColor(!writeDepthMask ? Color.LIME : Color.SALMON);
        hudFont.draw(spriteBatch,
            "[2] Pisanje globine (depthMask): " + (writeDepthMask ? "TRUE (zakriva zadnje prosojne)" : "FALSE (pravilno za prosojne)"),
            x, y);
        y -= lineStep;

        hudFont.setColor(Color.CYAN);
        hudFont.draw(spriteBatch,
            "[3] Mešanje (Blending): " + (useAdditiveBlending ? "Aditivno (SRC_ALPHA, ONE)" : "Alfa (SRC_ALPHA, ONE_MINUS_SRC_ALPHA)"),
            x, y);
        y -= lineStep;

        hudFont.setColor(Color.VIOLET);
        hudFont.draw(spriteBatch,
            "[4] Leva plošča (AlphaTest): " + (useAlphaTest ? "Alfa izrez (prag 0.5, trd rob)" : "Gladka polprosojnost (Blending)"),
            x, y);
        y -= lineStep;

        hudFont.setColor(Color.WHITE);
        hudFont.draw(spriteBatch,
            String.format("[Q/E] Neprosojnost (opacity): %.0f%%   |   [R] Ponastavi   |   [TAB] Predogled postavitve   |    Miška: vrtenje / zoom", opacity * 100f),
            x, y);

        hudFont.setColor(Color.LIGHT_GRAY);
        hudFont.draw(spriteBatch,
            "Levo: AlphaTest   |   Sredina: 3 zaporedne plošče (R/G/B)   |   Desno: presekajoči se plošči (križ)",
            x, 28f);


        spriteBatch.end();
    }

    @Override
    public void resize(int width, int height) {
        camera.viewportWidth = width;
        camera.viewportHeight = height;
        camera.update();

        hudCamera.setToOrtho(false, width, height);
        BuildingDemo.resize(width, height);
    }

    private void toggleViewMode() {
        showBuildingPreview = !showBuildingPreview;
        Gdx.input.setInputProcessor(showBuildingPreview ? BuildingDemo.getInputProcessor() : cameraController);
    }

    @Override
    public void dispose() {
        defaultBatch.dispose();
        noSortBatch.dispose();
        spriteBatch.dispose();
        hudFont.dispose();
        if (patternTexture != null) {
            patternTexture.dispose();
        }
        for (Model model : models) {
            model.dispose();
        }
        BuildingDemo.dispose();
    }
}
