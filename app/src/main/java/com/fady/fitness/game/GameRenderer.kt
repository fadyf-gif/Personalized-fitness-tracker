package com.fady.fitness.game

import android.content.Context
import android.graphics.BitmapFactory
import android.view.Surface
import android.view.SurfaceView
import com.fady.fitness.game.logic.Celebration
import com.fady.fitness.game.logic.FoodCatalog
import com.fady.fitness.game.logic.ItemHeight
import com.fady.fitness.game.logic.RunState
import com.fady.fitness.game.logic.Tuning
import com.google.android.filament.Camera
import com.google.android.filament.ColorGrading
import com.google.android.filament.Colors
import com.google.android.filament.Engine
import com.google.android.filament.EntityManager
import com.google.android.filament.Filament
import com.google.android.filament.IndirectLight
import com.google.android.filament.LightManager
import com.google.android.filament.Renderer
import com.google.android.filament.Scene
import com.google.android.filament.Skybox
import com.google.android.filament.SwapChain
import com.google.android.filament.Texture
import com.google.android.filament.TextureSampler
import com.google.android.filament.ToneMapper
import com.google.android.filament.View
import com.google.android.filament.Viewport
import com.google.android.filament.android.DisplayHelper
import com.google.android.filament.android.TextureHelper
import com.google.android.filament.android.UiHelper
import com.google.android.filament.gltfio.AssetLoader
import com.google.android.filament.gltfio.FilamentAsset
import com.google.android.filament.gltfio.FilamentInstance
import com.google.android.filament.gltfio.Gltfio
import com.google.android.filament.gltfio.ResourceLoader
import com.google.android.filament.gltfio.UbershaderProvider
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

enum class GraphicsQuality { HIGH, LOW }

enum class SceneMode { INTRO, RUNNING, FINISH }

/**
 * Filament renderer for Journey to Fitness. Owns all GPU resources; everything is created once and
 * pooled, so the per-frame path does no allocation. Call [destroy] exactly once.
 */
class GameRenderer(private val context: Context, private val surfaceView: SurfaceView, quality: GraphicsQuality, backend: Engine.Backend = Engine.Backend.DEFAULT) {

    companion object {
        private var nativeReady = false
        fun initNative() {
            if (!nativeReady) { Filament.init(); Gltfio.init(); nativeReady = true }
        }
        private const val ROAD_SEG = 40f
        private const val VIEW_AHEAD = 170f
        private const val VIEW_BEHIND = 14f
        private const val FOOD_SCALE = 1.55f
    }

    var quality = quality; private set
    val engine: Engine
    private val renderer: Renderer
    private val scene: Scene
    private val view: View
    private val camera: Camera
    private val cameraEntity: Int
    private val uiHelper = UiHelper(UiHelper.ContextErrorPolicy.DONT_CHECK)
    private val displayHelper = DisplayHelper(context)
    private var swapChain: SwapChain? = null
    private val materialProvider: UbershaderProvider
    private val assetLoader: AssetLoader
    private val resourceLoader: ResourceLoader
    private val sun: Int
    private var indirectLight: IndirectLight? = null
    private var skybox: Skybox? = null
    private val assets = mutableListOf<FilamentAsset>()
    private val textures = mutableListOf<Texture>()

    private val tm get() = engine.transformManager
    private val rm get() = engine.renderableManager

    // ------------------------------------------------------------------ pools
    /** A set of instances of one GLB that can be shown/hidden and moved without allocation. */
    private inner class Pool(path: String, count: Int, shadows: Boolean = true) {
        val instances: Array<FilamentInstance>
        private val renderables: Array<IntArray>
        private val shown: BooleanArray
        private var cursor = 0
        init {
            val arr = arrayOfNulls<FilamentInstance>(count)
            val asset = assetLoader.createInstancedAsset(GameAssets.readBuffer(context, path), arr)
                ?: error("Could not load $path")
            resourceLoader.loadResources(asset)
            asset.releaseSourceData()
            assets += asset
            @Suppress("UNCHECKED_CAST")
            instances = arr as Array<FilamentInstance>
            renderables = Array(count) { i ->
                instances[i].entities.filter { rm.hasComponent(it) }.map { rm.getInstance(it) }.toIntArray()
            }
            shown = BooleanArray(count) { true }
            instances.forEach { inst -> scene.addEntities(inst.entities) }
            renderables.forEach { r -> r.forEach { ri -> rm.setCastShadows(ri, shadows); rm.setReceiveShadows(ri, true) } }
            for (i in 0 until count) setVisible(i, false)
        }
        fun setVisible(i: Int, v: Boolean) {
            if (shown[i] == v) return
            shown[i] = v
            renderables[i].forEach { rm.setLayerMask(it, 0xff, if (v) 0x01 else 0x00) }
        }
        fun begin() { cursor = 0 }
        /** Places the next free instance; returns false when the pool is exhausted. */
        fun place(x: Float, y: Float, z: Float, rotY: Float, scale: Float = 1f): Boolean {
            if (cursor >= instances.size) return false
            val i = cursor++
            setTRS(instances[i].root, x, y, z, rotY, scale)
            setVisible(i, true)
            return true
        }
        fun end() { for (i in cursor until instances.size) setVisible(i, false) }
        fun setShadows(v: Boolean) = renderables.forEach { r -> r.forEach { rm.setCastShadows(it, v) } }
    }

    /** Unbounded growth with a gentle knee: linear to 1, then logarithmic so it never stops or explodes. */
    private fun grow(w: Float): Float = if (w <= 1f) max(0f, w) else 1f + 0.95f * kotlin.math.ln(w.toDouble()).toFloat()

    /** Drives the body change: blend shapes when the model has them, bone scaling when it does not,
     *  so a purchased model without blend shapes still grows muscle and curves. */
    private fun applyShape(athletic: Float, belly: Float, hips: Float) {
        if (!active.custom || !cfg.boneScaleGrowth) {
            runCatching { rm.setMorphWeights(active.bodyRi, morph, 0) }
            if (!active.custom) return
        }
        scaleBone("chest", 1f + 0.22f * athletic + 0.10f * belly, 1f, 1f + 0.26f * belly + 0.10f * athletic)
        scaleBone("spine", 1f + 0.14f * athletic + 0.20f * belly, 1f, 1f + 0.34f * belly)
        scaleBone("hips", 1f + 0.26f * hips, 1f, 1f + 0.30f * hips)
        for (side in listOf("L", "R")) {
            scaleBone("upperarm_$side", 1f + 0.30f * athletic, 1f, 1f + 0.30f * athletic)
            scaleBone("thigh_$side", 1f + 0.18f * athletic + 0.22f * hips, 1f, 1f + 0.18f * athletic + 0.22f * hips)
        }
    }

    private val sm = FloatArray(16)
    private fun scaleBone(name: String, sx: Float, sy: Float, sz: Float) {
        val e = active.joints[name] ?: return
        if (e == 0) return
        val ti = tm.getInstance(e)
        if (ti == 0) return
        tm.getTransform(ti, sm)
        sm[0] *= sx; sm[1] *= sx; sm[2] *= sx
        sm[4] *= sy; sm[5] *= sy; sm[6] *= sy
        sm[8] *= sz; sm[9] *= sz; sm[10] *= sz
        tm.setTransform(ti, sm)
    }

    private val mat = FloatArray(16)
    private fun setTRS(entity: Int, x: Float, y: Float, z: Float, rotY: Float, s: Float, roll: Float = 0f) {
        val cy = cos(rotY); val sy = sin(rotY); val cr = cos(roll); val sr = sin(roll)
        // R = Ry * Rz(roll), column-major
        mat[0] = cy * cr * s; mat[1] = sr * s; mat[2] = -sy * cr * s; mat[3] = 0f
        mat[4] = -cy * sr * s; mat[5] = cr * s; mat[6] = sy * sr * s; mat[7] = 0f
        mat[8] = sy * s; mat[9] = 0f; mat[10] = cy * s; mat[11] = 0f
        mat[12] = x; mat[13] = y; mat[14] = z; mat[15] = 1f
        tm.setTransform(tm.getInstance(entity), mat)
    }

    private val road: Pool
    private val buildings: List<Pool>
    private val trees: Pool
    private val lamps: Pool
    private val benches: Pool
    private val planters: Pool
    private val billboards: List<Pool>
    private val finishArch: Pool
    private val sky: Pool
    private val foods: Map<String, Pool>
    private val ringsHealthy: Pool
    private val ringsUnhealthy: Pool
    private val sparkHealthy: Pool
    private val sparkUnhealthy: Pool

    // -------------------------------------------------------------- characters
    private inner class Character(sex: String) {
        val custom: Boolean
        val asset: FilamentAsset
        val instance: FilamentInstance
        val animator get() = instance.animator
        val root: Int
        val body: Int
        val bodyRi: Int
        val hair = HashMap<String, IntArray>()
        val clips = HashMap<String, Int>()
        val joints = HashMap<String, Int>()
        val allRenderables: IntArray
        var inScene = false
        init {
            val (path, isCustom) = GameAssets.modelPath(context, sex)
            custom = isCustom
            asset = assetLoader.createAsset(GameAssets.readBuffer(context, path)) ?: error("Could not load $path")
            resourceLoader.loadResources(asset)
            asset.releaseSourceData()
            assets += asset
            instance = asset.instance
            root = asset.root
            // A bought model will not be called "body"; fall back to its largest renderable.
            body = asset.getEntitiesByName("body").firstOrNull { rm.hasComponent(it) }
                ?: asset.entities.firstOrNull { rm.hasComponent(it) } ?: 0
            bodyRi = if (body != 0) rm.getInstance(body) else 0
            for (style in GameAssets.HAIR_STYLES) {
                hair[style] = asset.getEntitiesByName("hair_$style").filter { rm.hasComponent(it) }.map { rm.getInstance(it) }.toIntArray()
            }
            for (i in 0 until animator.animationCount) clips[animator.getAnimationName(i)] = i
            val remap = GameAssets.characterConfig(context).bones
            for (j in listOf("hips", "spine", "chest", "head", "upperarm_L", "upperarm_R", "forearm_L", "forearm_R",
                             "thigh_L", "thigh_R")) {
                val n = remap[j] ?: j
                joints[j] = asset.getEntitiesByName(n).firstOrNull { !rm.hasComponent(it) } ?: asset.getFirstEntityByName(n)
            }
            allRenderables = asset.entities.filter { rm.hasComponent(it) }.map { rm.getInstance(it) }.toIntArray()
            allRenderables.forEach { rm.setCastShadows(it, true); rm.setReceiveShadows(it, true) }
        }
        fun show(v: Boolean) {
            if (v == inScene) return
            inScene = v
            if (v) scene.addEntities(asset.entities) else scene.removeEntities(asset.entities)
        }
        /** Mesh entity by node name (joints share some names, e.g. "head", so skip non-renderables). */
        fun mesh(name: String): Int = asset.getEntitiesByName(name).firstOrNull { rm.hasComponent(it) } ?: 0
        fun primitiveMaterial(entity: Int, index: Int): com.google.android.filament.MaterialInstance? {
            if (entity == 0 || !rm.hasComponent(entity)) return null
            val ri = rm.getInstance(entity)
            return if (index < rm.getPrimitiveCount(ri)) rm.getMaterialInstanceAt(ri, index) else null
        }
    }

    private val male: Character
    private val female: Character
    private val cfg = GameAssets.characterConfig(context)
    private var active: Character
    private var look: AvatarLook? = null
    private var faceTexture: Texture? = null
    private val sampler by lazy { TextureSampler(TextureSampler.MinFilter.LINEAR_MIPMAP_LINEAR, TextureSampler.MagFilter.LINEAR, TextureSampler.WrapMode.CLAMP_TO_EDGE) }

    // --------------------------------------------------------------- animation
    private var curClip = "idle"; private var curT = 0f
    private var prevClip = "idle"; private var prevT = 0f
    private var fadeDur = 0f; private var fadeT = 1f
    private var collectT = -1f
    private var lean = 0f
    private val morph = FloatArray(3)

    // ------------------------------------------------------------------ camera
    private val eye = floatArrayOf(2.4f, 1.9f, 4.6f)
    private val target = floatArrayOf(0f, 1.1f, 0f)
    private var mode = SceneMode.INTRO
    private var introAngle = 0f

    // --------------------------------------------------------------- particles
    private class Particle { var x = 0f; var y = 0f; var z = 0f; var vx = 0f; var vy = 0f; var vz = 0f; var life = -1f; var healthy = true }
    private val particles = Array(60) { Particle() }

    var width = 1; private set
    var height = 1; private set

    init {
        initNative()
        engine = Engine.create(backend)
        renderer = engine.createRenderer()
        scene = engine.createScene()
        view = engine.createView()
        cameraEntity = EntityManager.get().create()
        camera = engine.createCamera(cameraEntity)
        view.scene = scene
        view.camera = camera
        camera.setExposure(1.0f)
        view.colorGrading = ColorGrading.Builder().toneMapper(ToneMapper.Filmic()).saturation(1.22f).contrast(1.06f).build(engine)

        materialProvider = UbershaderProvider(engine)
        assetLoader = AssetLoader(engine, materialProvider, EntityManager.get())
        resourceLoader = ResourceLoader(engine)

        // Lighting: warm sun with shadows + soft sky ambient (1-band SH) + fog for depth.
        sun = EntityManager.get().create()
        LightManager.Builder(LightManager.Type.SUN)
            .color(1.0f, 0.96f, 0.9f).intensity(3.0f).direction(-0.45f, -1.0f, 0.35f)
            .sunAngularRadius(1.6f).castShadows(true)
            .shadowOptions(LightManager.ShadowOptions().apply { mapSize = 2048; shadowCascades = 2; shadowFar = 70f; stable = false })
            .build(engine, sun)
        scene.addEntity(sun)
        indirectLight = IndirectLight.Builder().irradiance(1, floatArrayOf(0.66f, 0.68f, 0.76f)).intensity(1.9f).build(engine)
        scene.indirectLight = indirectLight
        skybox = Skybox.Builder().color(0.72f, 0.82f, 0.95f, 1f).build(engine)
        scene.skybox = skybox
        view.fogOptions = View.FogOptions().apply {
            enabled = true; distance = 40f; density = 0.006f; height = 0f; heightFalloff = 0.04f
            color = floatArrayOf(0.86f, 0.84f, 0.86f); maximumOpacity = 0.85f
        }

        sky = Pool("game/env/sky.glb", 1, shadows = false)
        road = Pool("game/env/road.glb", 7, shadows = false)
        buildings = (0 until GameAssets.BUILDINGS).map { Pool("game/env/building_$it.glb", 9) }
        trees = Pool("game/env/tree.glb", 34)
        lamps = Pool("game/env/lamp.glb", 34)
        benches = Pool("game/env/bench.glb", 12)
        planters = Pool("game/env/planter.glb", 12)
        billboards = (0 until GameAssets.BILLBOARDS).map { Pool("game/env/billboard_$it.glb", 3) }
        finishArch = Pool("game/env/finish_arch.glb", 1)
        foods = FoodCatalog.all.associate { it.key to Pool("game/foods/${it.key}.glb", 4) }
        ringsHealthy = Pool("game/env/ring_healthy.glb", 24, shadows = false)
        ringsUnhealthy = Pool("game/env/ring_unhealthy.glb", 24, shadows = false)
        sparkHealthy = Pool("game/env/sparkle_healthy.glb", 30, shadows = false)
        sparkUnhealthy = Pool("game/env/sparkle_unhealthy.glb", 30, shadows = false)
        male = Character("male")
        female = Character("female")
        active = male
        applyQuality(quality)

        uiHelper.renderCallback = object : UiHelper.RendererCallback {
            override fun onNativeWindowChanged(surface: Surface) {
                swapChain?.let { engine.destroySwapChain(it) }
                swapChain = engine.createSwapChain(surface)
                surfaceView.display?.let { displayHelper.attach(renderer, it) }
            }
            override fun onDetachedFromSurface() {
                displayHelper.detach()
                swapChain?.let { engine.destroySwapChain(it); engine.flushAndWait() }
                swapChain = null
            }
            override fun onResized(w: Int, h: Int) {
                width = max(1, w); height = max(1, h)
                view.viewport = Viewport(0, 0, width, height)
                updateProjection()
            }
        }
        uiHelper.attachTo(surfaceView)
    }

    private fun updateProjection() {
        val aspect = width.toDouble() / height.toDouble()
        val fov = if (aspect < 1.0) 62.0 else 48.0
        camera.setProjection(fov, aspect, 0.2, 650.0, Camera.Fov.VERTICAL)
    }

    fun applyQuality(q: GraphicsQuality) {
        quality = q
        val high = q == GraphicsQuality.HIGH
        view.setShadowingEnabled(high)
        view.antiAliasing = if (high) View.AntiAliasing.FXAA else View.AntiAliasing.NONE
        view.multiSampleAntiAliasingOptions = View.MultiSampleAntiAliasingOptions().apply { enabled = high; sampleCount = 4 }
        view.dynamicResolutionOptions = View.DynamicResolutionOptions().apply { enabled = !high; minScale = 0.6f; maxScale = 1.0f }
        view.bloomOptions = View.BloomOptions().apply { enabled = high; strength = 0.12f; levels = 6 }
        view.renderQuality = View.RenderQuality().apply { hdrColorBuffer = if (high) View.QualityLevel.MEDIUM else View.QualityLevel.LOW }
    }

    // ----------------------------------------------------------------- avatar
    fun setAvatar(a: AvatarLook) {
        if (look?.key == a.key) return
        look = a
        val c = if (a.female) female else male
        if (c !== active) active.show(false)
        active = c
        active.show(true)
        if (active.custom) {                       // a purchased model ships its own textures and hair
            morph[0] = a.build; morph[1] = 0f; morph[2] = a.hipBase
            applyShape(morph[0], morph[1], morph[2])
            return
        }
        // hair style
        for ((style, ris) in active.hair) ris.forEach { rm.setLayerMask(it, 0xff, if (style == a.hair) 0x01 else 0x00) }
        // One baked atlas drives the whole character: face, skin, kit, hair and shoes are painted in
        // that avatar's own colours, so nothing is lit or shaded differently from anything else.
        val path = a.texture.ifBlank { "skins/${a.key}.webp" }
        val bmp = runCatching { context.assets.open("game/$path").use { BitmapFactory.decodeStream(it) } }.getOrNull()
            ?: context.assets.open("game/${a.face}").use { BitmapFactory.decodeStream(it) }
        val tex = Texture.Builder().width(bmp.width).height(bmp.height).levels(0xff).sampler(Texture.Sampler.SAMPLER_2D)
            .usage(Texture.Usage.DEFAULT or Texture.Usage.GEN_MIPMAPPABLE)
            .format(Texture.InternalFormat.SRGB8_A8).build(engine)
        TextureHelper.setBitmap(engine, tex, 0, bmp)
        tex.generateMipmaps(engine)
        active.allRenderables.forEach { ri ->
            for (i in 0 until rm.getPrimitiveCount(ri)) {
                val mi = rm.getMaterialInstanceAt(ri, i)
                if (mi.name != "outline") runCatching { mi.setParameter("baseColorMap", tex, sampler) }
            }
        }
        faceTexture?.let { old -> engine.destroyTexture(old); textures.remove(old) }
        faceTexture = tex; textures += tex
        morph[0] = a.build; morph[1] = 0f; morph[2] = a.hipBase
        applyShape(morph[0], morph[1], morph[2])
    }



    // ------------------------------------------------------------- animation
    private fun play(clip: String, fade: Float) {
        if (clip == curClip) return
        prevClip = curClip; prevT = curT; curClip = clip; curT = 0f; fadeDur = fade; fadeT = 0f
    }

    private fun clipIndex(name: String) = active.clips[name] ?: active.clips["idle"] ?: 0

    private fun advanceAnimation(dt: Float, rate: Float) {
        val anim = active.animator
        val ci = clipIndex(curClip); val pi = clipIndex(prevClip)
        val loopCur = curClip == "run" || curClip == "idle" || curClip.startsWith("dance")
        val durC = anim.getAnimationDuration(ci); val durP = anim.getAnimationDuration(pi)
        curT += dt * rate
        if (loopCur) { if (durC > 0f) curT %= durC } else curT = min(curT, durC)
        prevT = min(prevT + dt * rate, durP)
        fadeT += dt
        anim.applyAnimation(ci, curT)
        // Female locomotion: blend runway catwalk -> power catwalk (same beat and phase) by fitness level.
        if (curClip == "run") blendAthleticRun(anim, ci, curT)
        if (fadeT < fadeDur) anim.applyCrossFade(pi, prevT, 1f - fadeT / fadeDur)
        // procedural collect gesture layered on the arms
        if (collectT >= 0f) {
            collectT += dt
            val k = if (collectT < 0.45f) sin(PI.toFloat() * collectT / 0.45f) else { collectT = -1f; 0f }
            rotateJointX("upperarm_R", -1.9f * k)
            rotateJointX("forearm_R", -0.7f * k)
        }
        anim.updateBoneMatrices()
    }

    /** 0 = relaxed runway walk, 1 = athletic power catwalk. Set each frame from the run's athletic level. */
    private var runAthletic = 0f

    private fun blendAthleticRun(anim: com.google.android.filament.gltfio.Animator, runIdx: Int, t: Float) {
        val athIdx = active.clips["run_athletic"] ?: return
        val w = runAthletic.coerceIn(0f, 1f).let { it * it * (3f - 2f * it) }
        if (w <= 0.001f) return
        val dur = anim.getAnimationDuration(athIdx)
        anim.applyAnimation(athIdx, if (dur > 0f) t % dur else t)
        // applyCrossFade mixes the current pose toward runIdx by alpha: alpha = 1 - w keeps w of the power walk
        if (w < 0.999f) anim.applyCrossFade(runIdx, t, 1f - w)
    }

    private val jm = FloatArray(16)
    private fun rotateJointX(name: String, angle: Float) {
        val e = active.joints[name] ?: return
        val ti = tm.getInstance(e)
        tm.getTransform(ti, jm)
        val c = cos(angle); val s = sin(angle)
        // M = M * Rx(angle): update columns 1 and 2
        for (r in 0..2) {
            val c1 = jm[4 + r]; val c2 = jm[8 + r]
            jm[4 + r] = c1 * c + c2 * s
            jm[8 + r] = -c1 * s + c2 * c
        }
        tm.setTransform(ti, jm)
    }

    fun triggerCollect(healthy: Boolean, lane: Int, z: Float, y: Float) {
        collectT = 0f
        var n = 0
        for (p in particles) {
            if (p.life >= 0f) continue
            p.life = 0f; p.healthy = healthy
            p.x = -lane * Tuning.LANE_WIDTH; p.y = y; p.z = z
            val a = n * 0.9f
            p.vx = cos(a) * 2.6f; p.vz = sin(a) * 1.5f + 3f; p.vy = 2.5f + (n % 3)
            if (++n >= 10) break
        }
    }

    // ------------------------------------------------------------------ modes
    fun showIntro() { mode = SceneMode.INTRO; play("idle", 0.3f) }
    fun startRun() { mode = SceneMode.RUNNING; play("run", 0.25f) }
    fun celebrate(c: Celebration) {
        mode = SceneMode.FINISH
        play(if (c == Celebration.FUNNY_FEMALE || c == Celebration.FUNNY_MALE) "dance_funny" else "dance_fit", 0.6f)
    }

    // ------------------------------------------------------------------ frame
    private var lastNanos = 0L

    /** Renders one frame. [run] may be null on the intro screen. */
    fun frame(frameTimeNanos: Long, run: RunState?, paused: Boolean) {
        val realDt = if (lastNanos == 0L) 1f / 60f else ((frameTimeNanos - lastNanos) / 1e9f).coerceIn(0f, 0.5f)
        val dt = min(realDt, 0.05f)          // animation step (smooth even after a hitch)
        val camStep = if (paused) 0f else realDt  // camera easing uses real time so it settles at any frame rate
        lastNanos = frameTimeNanos
        val step = if (paused) 0f else dt
        val d = run?.distance ?: 0f
        val px = -(run?.laneX ?: 0f)
        val py = run?.y ?: 0f

        // character pose
        if (run != null && mode == SceneMode.RUNNING) {
            when {
                run.airborne -> play("jump", 0.12f)
                run.sliding -> play("slide", 0.12f)
                else -> play("run", 0.18f)
            }
        }
        val female = look?.female == true
        // Playback is locked to ground speed: the planted foot then travels backwards at exactly the
        // speed the world moves, which is what removes the skating.
        val speedRatio = (run?.speed ?: Tuning.START_SPEED) / max(0.5f, cfg.runSpeed)
        val rate = if (mode == SceneMode.RUNNING && (curClip == "run" || curClip == "run_athletic")) speedRatio else 1f
        runAthletic = run?.athletic ?: (look?.build ?: 0f)
        if (!paused) advanceAnimation(step, rate) else active.animator.updateBoneMatrices()
        val targetLean = if (mode == SceneMode.RUNNING && run != null) ((-run.lane * Tuning.LANE_WIDTH) - px) * 0.09f else 0f
        lean += (targetLean - lean) * min(1f, step * 10f)
        val faceY = if (mode == SceneMode.INTRO) (PI.toFloat() + 0.35f * sin(introAngle)) else 0f
        setTRS(active.root, px, py, d, if (mode == SceneMode.INTRO) faceY else 0f, cfg.scale, lean)
        if (run != null) {
            val f = look?.female == true
            // Growth never stops: past the first full step the shape keeps swelling, just more slowly,
            // so the mesh stays intact however many treats are collected.
            val ath = grow(run.athletic); val fat = grow(run.fat)
            morph[0] = ath; morph[1] = if (f) 0f else fat; morph[2] = (if (f) fat else 0f) + (look?.hipBase ?: 0f)
            applyShape(morph[0], morph[1], morph[2])
        }

        // camera
        when (mode) {
            SceneMode.INTRO -> {
                introAngle += step * 0.5f
                // Frame the avatar in the upper half, between the title and the start panel.
                follow(eye, 0f + 0.4f * sin(introAngle), 1.35f, -6.3f, camStep, 3f)
                follow(target, 0f, -0.2f, 0f, camStep, 3f)
            }
            SceneMode.RUNNING -> {
                // Close chase camera: the avatar fills more of the screen so outfits, physique and animation read clearly.
                follow(eye, px * 0.6f, 3.05f + py * 0.3f, d - 5.0f, camStep, 8f)
                follow(target, px * 0.8f, 1.35f + py * 0.25f, d + 9f, camStep, 10f)
            }
            SceneMode.FINISH -> {
                follow(eye, px - 2.4f, 1.8f, d + 4.6f, camStep, 1.6f)
                follow(target, px, 1.05f, d, camStep, 2.2f)
            }
        }
        camera.lookAt(eye[0].toDouble(), eye[1].toDouble(), eye[2].toDouble(), target[0].toDouble(), target[1].toDouble(), target[2].toDouble(), 0.0, 1.0, 0.0)

        layoutWorld(d, run, frameTimeNanos)
        updateParticles(step)

        val sc = swapChain ?: return
        if (!uiHelper.isReadyToRender) return
        if (renderer.beginFrame(sc, frameTimeNanos)) {
            renderer.render(view)
            renderer.endFrame()
        }
    }

    private fun follow(v: FloatArray, x: Float, y: Float, z: Float, dt: Float, rate: Float) {
        val k = 1f - exp(-rate * max(dt, 1f / 120f))
        v[0] += (x - v[0]) * k; v[1] += (y - v[1]) * k; v[2] += (z - v[2]) * k
    }

    private fun hash(i: Int): Int { var h = i * 374761393; h = (h xor (h ushr 13)) * 1274126177; return h xor (h ushr 16) }

    private fun layoutWorld(d: Float, run: RunState?, nanos: Long) {
        val z0 = d - VIEW_BEHIND; val z1 = d + VIEW_AHEAD
        val len = run?.length ?: Tuning.TRACK_LENGTH
        val high = quality == GraphicsQuality.HIGH
        sky.begin(); sky.place(eye[0], 0f, eye[2], 0f); sky.end()

        road.begin()
        var k = floor(z0 / ROAD_SEG).toInt()
        while (k * ROAD_SEG < z1 + ROAD_SEG && k * ROAD_SEG < len + 120f) { road.place(0f, 0f, k * ROAD_SEG, 0f); k++ }
        road.end()

        buildings.forEach { it.begin() }
        for (side in intArrayOf(-1, 1)) {
            var slot = floor(z0 / 13f).toInt()
            while (slot * 13f < z1) {
                val v = (abs(hash(slot * 2 + if (side > 0) 1 else 0)) % GameAssets.BUILDINGS)
                val ok = buildings[v].place(side * 17.5f, 0f, slot * 13f + 6.5f, if (side > 0) PI.toFloat() else 0f)
                if (!ok) buildings[(v + 1) % GameAssets.BUILDINGS].place(side * 17.5f, 0f, slot * 13f + 6.5f, if (side > 0) PI.toFloat() else 0f)
                slot++
            }
        }
        buildings.forEach { it.end() }

        trees.begin(); lamps.begin(); benches.begin(); planters.begin()
        var s = floor(z0 / 12f).toInt()
        while (s * 12f < z1) {
            for (side in intArrayOf(-1, 1)) {
                val x = side * 6.9f
                if ((s + if (side > 0) 1 else 0) % 2 == 0) trees.place(x, 0.18f, s * 12f, (hash(s) % 6).toFloat())
                else lamps.place(x, 0.18f, s * 12f, if (side > 0) PI.toFloat() else 0f)
                if (high && abs(hash(s * 5 + side)) % 5 == 0) benches.place(side * 5.6f, 0.18f, s * 12f + 6f, if (side > 0) -PI.toFloat() / 2 else PI.toFloat() / 2)
                if (high && abs(hash(s * 7 + side)) % 6 == 0) planters.place(side * 5.8f, 0.18f, s * 12f + 3f, PI.toFloat() / 2)
            }
            s++
        }
        trees.end(); lamps.end(); benches.end(); planters.end()

        billboards.forEach { it.begin() }
        var b = floor(z0 / 150f).toInt()
        while (b * 150f < z1) {
            if (b > 0) billboards[abs(hash(b)) % GameAssets.BILLBOARDS].place(if (b % 2 == 0) 10.5f else -10.5f, 0f, b * 150f + 40f, PI.toFloat())
            b++
        }
        billboards.forEach { it.end() }

        finishArch.begin(); if (len in z0..(z1 + 200f)) finishArch.place(0f, 0f, len, 0f); finishArch.end()

        // food items with their glow rings
        foods.values.forEach { it.begin() }
        ringsHealthy.begin(); ringsUnhealthy.begin()
        if (run != null) {
            val t = nanos / 1e9f
            for (sp in run.spawns) {
                if (sp.z < z0) continue
                if (sp.z > z1) break
                if (run.isTaken(sp.id)) continue
                val x = -sp.lane * Tuning.LANE_WIDTH
                val y = (if (sp.height == ItemHeight.HIGH) Tuning.HIGH_ITEM_Y else Tuning.GROUND_ITEM_Y) + 0.12f * sin(t * 2.6f + sp.id)
                foods[sp.food.key]?.place(x, y, sp.z, t * 1.6f + sp.id, FOOD_SCALE)
                (if (sp.food.healthy) ringsHealthy else ringsUnhealthy).place(x, 0.04f, sp.z, 0f, if (sp.height == ItemHeight.HIGH) 0.8f else 1.25f)
            }
        }
        foods.values.forEach { it.end() }
        ringsHealthy.end(); ringsUnhealthy.end()
    }

    private fun updateParticles(dt: Float) {
        sparkHealthy.begin(); sparkUnhealthy.begin()
        for (p in particles) {
            if (p.life < 0f) continue
            p.life += dt
            if (p.life > 0.7f) { p.life = -1f; continue }
            p.vy -= 9f * dt
            p.x += p.vx * dt; p.y += p.vy * dt; p.z += p.vz * dt
            val scale = 1.4f * (1f - p.life / 0.7f)
            (if (p.healthy) sparkHealthy else sparkUnhealthy).place(p.x, p.y, p.z, p.life * 6f, scale)
        }
        sparkHealthy.end(); sparkUnhealthy.end()
    }

    fun resetFrameClock() { lastNanos = 0L }

    fun destroy() {
        uiHelper.detach()
        swapChain?.let { engine.destroySwapChain(it) }
        engine.flushAndWait()
        assets.forEach { assetLoader.destroyAsset(it) }
        textures.forEach { engine.destroyTexture(it) }
        materialProvider.destroyMaterials()
        materialProvider.destroy()
        assetLoader.destroy()
        resourceLoader.destroy()
        engine.destroyEntity(sun)
        indirectLight?.let { engine.destroyIndirectLight(it) }
        skybox?.let { engine.destroySkybox(it) }
        engine.destroyRenderer(renderer)
        engine.destroyView(view)
        engine.destroyScene(scene)
        engine.destroyCameraComponent(cameraEntity)
        EntityManager.get().destroy(cameraEntity)
        engine.destroy()
    }
}
