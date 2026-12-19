package com.presetcam.domain.upscale

import com.presetcam.domain.ai.CommercialLicence

/** How far a model is from running in PresetCam. */
enum class ShortlistStatus(val label: String) {
    /** Converted, published in the models release and checked loadable on LiteRT 1.4.0. */
    PUBLISHED("Published"),

    /** Licence and graph fit; needs converting with the models workflow. */
    CONVERT("To convert"),

    /** Worth trying later; a known limit stops it being first choice. */
    LATER("Later"),

    /** Not usable: licence, size or ops. */
    REJECTED("Rejected"),
}

/**
 * One on-device model looked at for upscale and repair, December 2026.
 *
 * @property licence the weights' licence when it is one PresetCam may ship; null when it is not,
 *   or was not checked because the model was ruled out for another reason.
 * @property sizeMb file size of the LiteRT model (fp16 weights where measured), approximate when
 *   not yet converted.
 * @property speed what is known of its speed on a phone GPU for a 256 window.
 * @property quality what it does well and badly on real photos.
 */
data class ShortlistEntry(
    val id: String,
    val kind: RepairKind,
    val name: String,
    val licence: CommercialLicence?,
    val sizeMb: Double?,
    val source: String,
    val speed: String,
    val quality: String,
    val status: ShortlistStatus,
    val note: String = "",
)

/**
 * The shortlist behind the repair chain. Only Apache 2.0, MIT and BSD weights are candidates;
 * everything else is listed as rejected so nobody re-checks it.
 */
object ModelShortlist {
    val entries: List<ShortlistEntry> = listOf(
        ShortlistEntry(
            id = "nafnet-sidd-denoise",
            kind = RepairKind.DENOISE,
            name = "NAFNet width-32 (SIDD)",
            licence = CommercialLicence.MIT,
            sizeMb = 62.5,
            source = "https://github.com/megvii-research/NAFNet",
            speed = "About 46 ms per 256 window on a Pixel 8a GPU, 110 ms end to end; GPU only (XNNPACK declines its fp16 graph)",
            quality = "Best real-sensor denoise on the list; keeps fine texture. Channel attention needs overlap blending",
            status = ShortlistStatus.PUBLISHED,
            note = "Scanned: every op on the GPU delegate. Replaces SCUNet",
        ),
        ShortlistEntry(
            id = "nafnet-gopro-deblur",
            kind = RepairKind.DEBLUR,
            name = "NAFNet width-32 (GoPro)",
            licence = CommercialLicence.MIT,
            sizeMb = 38.0,
            source = "https://github.com/megvii-research/NAFNet",
            speed = "About 42 ms per 256 window on a Pixel 8a GPU, 97 ms end to end; GPU only",
            quality = "Fixes hand-shake and light motion blur; trained on GoPro scenes, so it can over-sharpen faces at full strength",
            status = ShortlistStatus.CONVERT,
            note = "Same graph shape as the SIDD model, so the same exporter and checks apply",
        ),
        ShortlistEntry(
            id = "realesr-general-2x",
            kind = RepairKind.UPSCALE,
            name = "Real-ESRGAN general x4v3, run as 2x",
            licence = CommercialLicence.BSD_3_CLAUSE,
            sizeMb = 4.9,
            source = "https://github.com/xinntao/Real-ESRGAN",
            speed = "Small compact network; fast on GPU (not yet measured on device)",
            quality = "Natural 2x with real-world degradations, JPEG included; can smear very fine texture",
            status = ShortlistStatus.PUBLISHED,
            note = "Scanned: 99% GPU. Its final clamp (RELU_0_TO_1) has no GPU kernel and forces a hop to CPU; drop it from the export",
        ),
        ShortlistEntry(
            id = "realesr-general-wdn-4x",
            kind = RepairKind.UPSCALE,
            name = "Real-ESRGAN general x4v3 + wdn-x4v3",
            licence = CommercialLicence.BSD_3_CLAUSE,
            sizeMb = 4.9,
            source = "https://github.com/xinntao/Real-ESRGAN",
            speed = "Same network as the 2x model at 4x output, so about four times the pixels to write",
            quality = "True 4x; the two weight sets can be mixed to set how much noise it removes while enlarging",
            status = ShortlistStatus.CONVERT,
        ),
        ShortlistEntry(
            id = "fbcnn-color",
            kind = RepairKind.COMPRESSION,
            name = "FBCNN colour",
            licence = CommercialLicence.APACHE_2_0,
            sizeMb = null,
            source = "https://github.com/jiaxi-jiang/FBCNN",
            speed = "Heavy U-Net; expect several times NAFNet's cost per window",
            quality = "Removes JPEG blocks and ringing with an adjustable quality factor; good for old or messaging-app photos",
            status = ShortlistStatus.LATER,
            note = "Weights size and op list to check after conversion",
        ),
        ShortlistEntry(
            id = "drunet-color",
            kind = RepairKind.DENOISE,
            name = "DRUNet colour",
            licence = CommercialLicence.MIT,
            sizeMb = null,
            source = "https://github.com/cszn/DPIR",
            speed = "Convolutions only, but large; slower than NAFNet",
            quality = "Adjustable noise level; trained on synthetic noise, so weaker on real phone noise",
            status = ShortlistStatus.LATER,
        ),
        ShortlistEntry(
            id = "deblurgan-v2-mobilenet",
            kind = RepairKind.DEBLUR,
            name = "DeblurGAN-v2 MobileNet",
            licence = CommercialLicence.BSD_3_CLAUSE,
            sizeMb = null,
            source = "https://github.com/VITA-Group/DeblurGANv2",
            speed = "About 2 million parameters; light",
            quality = "Fast but softer and less faithful than NAFNet GoPro",
            status = ShortlistStatus.LATER,
            note = "Licence is BSD-style; confirm wording before shipping",
        ),
        ShortlistEntry(
            id = "xlsr-quicksrnet",
            kind = RepairKind.UPSCALE,
            name = "Qualcomm XLSR / QuickSRNet",
            licence = CommercialLicence.BSD_3_CLAUSE,
            sizeMb = 0.2,
            source = "https://github.com/quic/ai-hub-models",
            speed = "Tiny (about 30 thousand parameters); real time",
            quality = "Trained on clean bicubic shrinking, so weak on real photos",
            status = ShortlistStatus.LATER,
            note = "Convert from the upstream weights rather than use compiled assets with an unclear licence",
        ),
        ShortlistEntry(
            id = "scunet-real-denoise",
            kind = RepairKind.DENOISE,
            name = "SCUNet (as exported now)",
            licence = CommercialLicence.APACHE_2_0,
            sizeMb = 81.0,
            source = "https://github.com/cszn/SCUNet",
            speed = "Mostly CPU even if it loaded: 5-D and 6-D tensors and true/false masks",
            quality = "Good real-noise model, but the export pads a true/false attention mask",
            status = ShortlistStatus.REJECTED,
            note = "PAD version 5 (true/false input); LiteRT 1.4.0 registers PAD up to version 4. This is the on-device error",
        ),
        ShortlistEntry(
            id = "codeformer-gfpgan",
            kind = RepairKind.DEBLUR,
            name = "CodeFormer, GFPGAN face restore",
            licence = null,
            sizeMb = null,
            source = "https://github.com/sczhou/CodeFormer",
            speed = "-",
            quality = "Face restoration",
            status = ShortlistStatus.REJECTED,
            note = "Licence not allowed (non-commercial weights)",
        ),
        ShortlistEntry(
            id = "swinir-hat",
            kind = RepairKind.UPSCALE,
            name = "SwinIR, HAT, DAT",
            licence = null,
            sizeMb = null,
            source = "https://github.com/JingyunLiang/SwinIR",
            speed = "Window attention with masks: same load problem as SCUNet and far too slow",
            quality = "Top benchmark scores, mostly on clean bicubic data",
            status = ShortlistStatus.REJECTED,
            note = "Ops and size",
        ),
    )

    /** The best ready or to-convert model for each kind, in chain order. */
    val firstChoice: Map<RepairKind, ShortlistEntry> =
        RepairKind.entries.mapNotNull { kind ->
            entries.firstOrNull { it.kind == kind && it.status in setOf(ShortlistStatus.PUBLISHED, ShortlistStatus.CONVERT) }
                ?.let { kind to it }
        }.toMap()
}
