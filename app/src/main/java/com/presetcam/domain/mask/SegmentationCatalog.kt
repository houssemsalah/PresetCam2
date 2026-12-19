package com.presetcam.domain.mask

import com.presetcam.domain.ai.CommercialLicence

/**
 * One on-device segmentation model the masks engine can use, with what it takes to feed it.
 * Figures come from the upstream model cards (December 2026). Files are mirrored to PresetCam's
 * own GitHub "models" release before the app downloads them, like the other AI models, so
 * [upstream] is where the weights come from, not where the phone fetches them.
 *
 * @property kinds the mask kinds it produces, through [labels].
 * @property sizeMb download size of the float model.
 * @property msS25 expected time for one run on a Galaxy S25 Ultra (GPU or NPU), from the
 *   published Pixel 6 / Snapdragon 8 Elite figures; to be measured on the phone.
 * @property peakMb working memory while it runs, for the memory gate.
 * @property trainingDataNote anything about the training data worth checking before shipping.
 */
data class SegmentationModel(
    val id: String,
    val name: String,
    val kinds: Set<SegmentKind>,
    val licence: CommercialLicence,
    val upstream: String,
    val sizeMb: Float,
    val inputWidth: Int,
    val inputHeight: Int,
    val resize: ResizeMode,
    val normalisation: Normalisation?,
    val outputClasses: Int,
    val activation: Activation,
    val labels: LabelMap?,
    val msS25: Int,
    val peakMb: Int,
    val priority: Int,
    val trainingDataNote: String? = null,
)

/**
 * The shortlist, best first within each job. Only Apache-2.0, MIT and BSD weights; excluded on
 * licence: RMBG 1.4 and 2.0 (non-commercial), SegFormer (NVIDIA non-commercial), EdgeSAM
 * (S-Lab), Depth Anything V2 Base/Large (CC BY-NC), CodeFormer/GFPGAN-style face models. ML Kit
 * Subject Segmentation works on the phone but is under Google's ML Kit terms rather than an open
 * licence, so it is left out by the same rule.
 */
object SegmentationCatalog {
    val SELFIE_MULTICLASS = SegmentationModel(
        id = "mediapipe-selfie-multiclass-256",
        name = "MediaPipe Selfie Multiclass",
        kinds = setOf(
            SegmentKind.PEOPLE, SegmentKind.BACKGROUND, SegmentKind.HAIR, SegmentKind.FACE_SKIN,
            SegmentKind.BODY_SKIN, SegmentKind.CLOTHES, SegmentKind.ACCESSORIES,
        ),
        licence = CommercialLicence.APACHE_2_0,
        upstream = "https://huggingface.co/litert-community/MediaPipe-ImageSegmenter-Selfie-Multiclass",
        sizeMb = 16.4f,
        inputWidth = 256,
        inputHeight = 256,
        resize = ResizeMode.STRETCH,
        normalisation = Normalisation.SIGNED,
        outputClasses = 6,
        activation = Activation.AUTO,
        labels = LabelMaps.SELFIE_MULTICLASS,
        msS25 = 50,
        peakMb = 120,
        priority = 1,
    )

    val HAIR = SegmentationModel(
        id = "mediapipe-hair-512",
        name = "MediaPipe Hair Segmenter",
        kinds = setOf(SegmentKind.HAIR),
        licence = CommercialLicence.APACHE_2_0,
        upstream = "https://huggingface.co/litert-community/MediaPipe-ImageSegmenter-Hair",
        sizeMb = 0.8f,
        inputWidth = 512,
        inputHeight = 512,
        resize = ResizeMode.STRETCH,
        normalisation = Normalisation.UNIT,
        outputClasses = 2,
        activation = Activation.AUTO,
        labels = LabelMaps.HAIR_BINARY,
        msS25 = 40,
        peakMb = 80,
        priority = 2,
        trainingDataNote = "The input tensor may have a fourth channel for the previous frame's mask (0 for a still photo); check the tensor shape when wiring it.",
    )

    val ADE20K_SCENE = SegmentationModel(
        id = "deeplabv3-mnv2-ade20k-257",
        name = "DeepLab v3 MobileNetV2 (ADE20K)",
        kinds = setOf(
            SegmentKind.SKY, SegmentKind.VEGETATION, SegmentKind.WATER, SegmentKind.MOUNTAINS,
            SegmentKind.ARCHITECTURE, SegmentKind.GROUND, SegmentKind.PEOPLE,
        ),
        licence = CommercialLicence.APACHE_2_0,
        upstream = "http://download.tensorflow.org/models/deeplabv3_mnv2_ade20k_train_2018_12_03.tar.gz",
        sizeMb = 9f,
        inputWidth = 257,
        inputHeight = 257,
        resize = ResizeMode.LETTERBOX,
        normalisation = Normalisation.SIGNED,
        outputClasses = 151,
        activation = Activation.SOFTMAX,
        labels = LabelMaps.ADE20K,
        msS25 = 80,
        peakMb = 150,
        priority = 1,
        trainingDataNote = "Weights Apache-2.0 (TensorFlow model zoo); trained on ADE20K, whose terms ask for a review before commercial shipping. Coarse at 257 px, so it relies on the guided refinement.",
    )

    val SKY_U2NET = SegmentationModel(
        id = "u2net-sky-320",
        name = "Sky segmentation (U²-Net)",
        kinds = setOf(SegmentKind.SKY),
        licence = CommercialLicence.MIT,
        upstream = "https://github.com/xiongzhu666/Sky-Segmentation-and-Post-processing",
        sizeMb = 176f,
        inputWidth = 320,
        inputHeight = 320,
        resize = ResizeMode.STRETCH,
        normalisation = Normalisation.UNIT,
        outputClasses = 1,
        activation = Activation.AUTO,
        labels = LabelMaps.SKY_BINARY,
        msS25 = 250,
        peakMb = 700,
        priority = 2,
        trainingDataNote = "MIT code and weights; training data not stated. Sharper sky edges than ADE20K, but 176 MB, so only for 12 GB phones and only when the user asks for a better sky.",
    )

    val SUBJECT_BIREFNET_LITE = SegmentationModel(
        id = "birefnet-lite-1024",
        name = "BiRefNet lite",
        kinds = setOf(SegmentKind.SUBJECT, SegmentKind.BACKGROUND),
        licence = CommercialLicence.MIT,
        upstream = "https://huggingface.co/ZhengPeng7/BiRefNet_lite",
        sizeMb = 180f,
        inputWidth = 1024,
        inputHeight = 1024,
        resize = ResizeMode.STRETCH,
        normalisation = null,
        outputClasses = 1,
        activation = Activation.SIGMOID,
        labels = LabelMaps.SUBJECT_BINARY,
        msS25 = 900,
        peakMb = 1500,
        priority = 1,
        trainingDataNote = "Best edges on any subject (pets, products, people); heavy. Uses ImageNet mean/std, not a single mean, so its input needs its own normalisation step.",
    )

    val OBJECTS_MOBILE_SAM = SegmentationModel(
        id = "mobilesam-1024",
        name = "MobileSAM (tap to select)",
        kinds = setOf(SegmentKind.OBJECT, SegmentKind.SUBJECT),
        licence = CommercialLicence.APACHE_2_0,
        upstream = "https://github.com/ChaoningZhang/MobileSAM",
        sizeMb = 50.3f,
        inputWidth = 1024,
        inputHeight = 1024,
        resize = ResizeMode.LETTERBOX,
        normalisation = null,
        outputClasses = 1,
        activation = Activation.SIGMOID,
        labels = null,
        msS25 = 55,
        peakMb = 400,
        priority = 2,
        trainingDataNote = "Encoder 26.6 MB runs once per photo (~48 ms on Snapdragon 8 Elite), decoder 23.7 MB per tap (~3 ms). Needs point or box prompts.",
    )

    val DEPTH_ANYTHING_V2_SMALL = SegmentationModel(
        id = "depth-anything-v2-small-518",
        name = "Depth Anything V2 Small",
        kinds = emptySet(),
        licence = CommercialLicence.APACHE_2_0,
        upstream = "https://huggingface.co/depth-anything/Depth-Anything-V2-Small",
        sizeMb = 94.3f,
        inputWidth = 518,
        inputHeight = 518,
        resize = ResizeMode.STRETCH,
        normalisation = null,
        outputClasses = 1,
        activation = Activation.PROBABILITIES,
        labels = null,
        msS25 = 25,
        peakMb = 370,
        priority = 1,
        trainingDataNote = "Only the Small checkpoint is Apache-2.0; Base, Large and Giant are CC BY-NC. Output is relative inverse depth: decode with DepthDecoder.closeness.",
    )

    val ALL: List<SegmentationModel> = listOf(
        SELFIE_MULTICLASS, HAIR, ADE20K_SCENE, SKY_U2NET, SUBJECT_BIREFNET_LITE, OBJECTS_MOBILE_SAM, DEPTH_ANYTHING_V2_SMALL,
    )

    /** The models that can produce [kind], best first. */
    fun forKind(kind: SegmentKind): List<SegmentationModel> = ALL.filter { kind in it.kinds }.sortedBy { it.priority }

    /**
     * The first model for [kind] that fits in [freeMb] of free memory with a safety margin, or
     * null. The full memory gate (DeviceGate) still decides before a run.
     */
    fun pick(kind: SegmentKind, freeMb: Int, safetyMb: Int = 600): SegmentationModel? =
        forKind(kind).firstOrNull { it.peakMb + safetyMb <= freeMb }
}
