package com.presetcam.domain.presetimport

/** Preset files written the way Lightroom Classic, Lightroom (cloud) and Camera Raw write them. */
object PresetSamples {
    /** A Lightroom Classic 13 preset made from a JPEG: incremental white balance, curves, grading. */
    val XMP_MODERN: String = """
<x:xmpmeta xmlns:x="adobe:ns:meta/" x:xmptk="Adobe XMP Core 7.0-c000 1.000000, 0000/00/00-00:00:00        ">
 <rdf:RDF xmlns:rdf="http://www.w3.org/1999/02/22-rdf-syntax-ns#">
  <rdf:Description rdf:about=""
    xmlns:crs="http://ns.adobe.com/camera-raw-settings/1.0/"
   crs:PresetType="Normal"
   crs:Cluster=""
   crs:UUID="5B1C2A1F0E3D4C2B9A8F7E6D5C4B3A29"
   crs:SupportsAmount="True"
   crs:SupportsColor="True"
   crs:SupportsMonochrome="True"
   crs:SupportsHighDynamicRange="True"
   crs:SupportsNormalDynamicRange="True"
   crs:SupportsSceneReferredProfiles="True"
   crs:SupportsOutputReferredProfiles="True"
   crs:CameraModelRestriction=""
   crs:Copyright=""
   crs:ContactInfo=""
   crs:Version="16.0"
   crs:ProcessVersion="15.4"
   crs:IncrementalTemperature="+12"
   crs:IncrementalTint="-4"
   crs:Exposure2012="+0.35"
   crs:Contrast2012="-15"
   crs:Highlights2012="-62"
   crs:Shadows2012="+38"
   crs:Whites2012="+10"
   crs:Blacks2012="-22"
   crs:Texture="+8"
   crs:Clarity2012="+12"
   crs:Dehaze="+5"
   crs:Vibrance="+18"
   crs:Saturation="-6"
   crs:ParametricShadows="+10"
   crs:ParametricDarks="0"
   crs:ParametricLights="-5"
   crs:ParametricHighlights="-20"
   crs:ParametricShadowSplit="25"
   crs:ParametricMidtoneSplit="50"
   crs:ParametricHighlightSplit="75"
   crs:Sharpness="40"
   crs:SharpenRadius="+1.0"
   crs:SharpenDetail="25"
   crs:SharpenEdgeMasking="30"
   crs:LuminanceSmoothing="10"
   crs:LuminanceNoiseReductionDetail="50"
   crs:LuminanceNoiseReductionContrast="0"
   crs:ColorNoiseReduction="25"
   crs:ColorNoiseReductionDetail="50"
   crs:ColorNoiseReductionSmoothness="50"
   crs:HueAdjustmentRed="0"
   crs:HueAdjustmentOrange="-6"
   crs:HueAdjustmentYellow="-18"
   crs:HueAdjustmentGreen="-35"
   crs:HueAdjustmentAqua="0"
   crs:HueAdjustmentBlue="-10"
   crs:HueAdjustmentPurple="0"
   crs:HueAdjustmentMagenta="0"
   crs:SaturationAdjustmentRed="0"
   crs:SaturationAdjustmentOrange="+4"
   crs:SaturationAdjustmentYellow="-20"
   crs:SaturationAdjustmentGreen="-45"
   crs:SaturationAdjustmentAqua="-10"
   crs:SaturationAdjustmentBlue="-25"
   crs:SaturationAdjustmentPurple="0"
   crs:SaturationAdjustmentMagenta="0"
   crs:LuminanceAdjustmentRed="0"
   crs:LuminanceAdjustmentOrange="+8"
   crs:LuminanceAdjustmentYellow="0"
   crs:LuminanceAdjustmentGreen="-10"
   crs:LuminanceAdjustmentAqua="0"
   crs:LuminanceAdjustmentBlue="-15"
   crs:LuminanceAdjustmentPurple="0"
   crs:LuminanceAdjustmentMagenta="0"
   crs:SplitToningShadowHue="210"
   crs:SplitToningShadowSaturation="12"
   crs:SplitToningHighlightHue="45"
   crs:SplitToningHighlightSaturation="15"
   crs:SplitToningBalance="+20"
   crs:ColorGradeMidtoneHue="30"
   crs:ColorGradeMidtoneSat="5"
   crs:ColorGradeShadowLum="-5"
   crs:ColorGradeMidtoneLum="0"
   crs:ColorGradeHighlightLum="+3"
   crs:ColorGradeBlending="60"
   crs:ColorGradeGlobalHue="0"
   crs:ColorGradeGlobalSat="0"
   crs:ColorGradeGlobalLum="0"
   crs:PostCropVignetteAmount="-18"
   crs:PostCropVignetteMidpoint="40"
   crs:PostCropVignetteFeather="70"
   crs:PostCropVignetteRoundness="0"
   crs:PostCropVignetteStyle="1"
   crs:PostCropVignetteHighlightContrast="0"
   crs:GrainAmount="22"
   crs:GrainSize="30"
   crs:GrainFrequency="55"
   crs:GrainSeed="1234"
   crs:ShadowTint="0"
   crs:RedHue="+12"
   crs:RedSaturation="+8"
   crs:GreenHue="0"
   crs:GreenSaturation="0"
   crs:BlueHue="-30"
   crs:BlueSaturation="+15"
   crs:ConvertToGrayscale="False"
   crs:ToneCurveName2012="Custom"
   crs:LensProfileEnable="0"
   crs:AutoLateralCA="0"
   crs:HasSettings="True">
   <crs:Name>
    <rdf:Alt>
     <rdf:li xml:lang="x-default">Warm Film 02</rdf:li>
    </rdf:Alt>
   </crs:Name>
   <crs:ShortName>
    <rdf:Alt>
     <rdf:li xml:lang="x-default"/>
    </rdf:Alt>
   </crs:ShortName>
   <crs:SortName>
    <rdf:Alt>
     <rdf:li xml:lang="x-default"/>
    </rdf:Alt>
   </crs:SortName>
   <crs:Group>
    <rdf:Alt>
     <rdf:li xml:lang="x-default">Film Looks</rdf:li>
    </rdf:Alt>
   </crs:Group>
   <crs:Description>
    <rdf:Alt>
     <rdf:li xml:lang="x-default"/>
    </rdf:Alt>
   </crs:Description>
   <crs:ToneCurvePV2012>
    <rdf:Seq>
     <rdf:li>0, 18</rdf:li>
     <rdf:li>64, 60</rdf:li>
     <rdf:li>192, 200</rdf:li>
     <rdf:li>255, 245</rdf:li>
    </rdf:Seq>
   </crs:ToneCurvePV2012>
   <crs:ToneCurvePV2012Red>
    <rdf:Seq>
     <rdf:li>0, 0</rdf:li>
     <rdf:li>255, 255</rdf:li>
    </rdf:Seq>
   </crs:ToneCurvePV2012Red>
   <crs:ToneCurvePV2012Green>
    <rdf:Seq>
     <rdf:li>0, 0</rdf:li>
     <rdf:li>255, 255</rdf:li>
    </rdf:Seq>
   </crs:ToneCurvePV2012Green>
   <crs:ToneCurvePV2012Blue>
    <rdf:Seq>
     <rdf:li>0, 12</rdf:li>
     <rdf:li>255, 240</rdf:li>
    </rdf:Seq>
   </crs:ToneCurvePV2012Blue>
   <crs:Look>
    <rdf:Description
     crs:Name="Adobe Color"
     crs:Amount="1"
     crs:UUID="B952C231111CD8E0ECCF14B86BAA7077">
     <crs:Group>
      <rdf:Alt>
       <rdf:li xml:lang="x-default">Profiles</rdf:li>
      </rdf:Alt>
     </crs:Group>
     <crs:Parameters>
      <rdf:Description
       crs:Version="16.0"
       crs:ProcessVersion="15.4"
       crs:ConvertToGrayscale="False"
       crs:Exposure2012="+4.00"
       crs:LookTable="E1095149FDB39D7A057BAB208837E2E1">
      </rdf:Description>
     </crs:Parameters>
    </rdf:Description>
   </crs:Look>
  </rdf:Description>
 </rdf:RDF>
</x:xmpmeta>
""".trimIndent()

    /** A Lightroom Classic 6 preset with raw white balance, split toning and a crop. */
    val LRTEMPLATE_CLASSIC: String = """
s = {
	id = "8E2B0A64-6C29-4E79-A4E3-0D7F8C1B2A33",
	internalName = "Moody Matte",
	title = ZSTR "${'$'}${'$'}${'$'}/AgDevelop/Presets/Moody=Moody Matte",
	type = "Develop",
	value = {
		settings = {
			AutoLateralCA = 0,
			Blacks2012 = -12,
			Clarity2012 = 15,
			ColorNoiseReduction = 25,
			Contrast2012 = 20,
			ConvertToGrayscale = false,
			EnableGradientBasedCorrections = true,
			Exposure2012 = -0.2,
			GradientBasedCorrections = {
				{
					CorrectionAmount = 1,
					CorrectionActive = true,
					LocalExposure2012 = -0.5,
					What = "Correction",
				},
			},
			GrainAmount = 0,
			HasCrop = true,
			CropTop = 0.05,
			CropBottom = 0.95,
			Highlights2012 = -40,
			-- the curve lifts the blacks for the matte look
			ParametricDarks = 0,
			ParametricHighlights = 0,
			ParametricLights = 0,
			ParametricShadows = 0,
			ProcessVersion = "10.0",
			Shadows2012 = 25,
			SplitToningBalance = -10,
			SplitToningHighlightHue = 50,
			SplitToningHighlightSaturation = 20,
			SplitToningShadowHue = 220,
			SplitToningShadowSaturation = 25,
			Temperature = 6500,
			Tint = 16,
			ToneCurveName2012 = "Custom",
			ToneCurvePV2012 = {
				0,
				40,
				128,
				120,
				255,
				235,
			},
			Vibrance = 10,
			WhiteBalance = "Custom",
			Whites2012 = 5,
			['Dehaze'] = 8,
		},
		uuid = "AA2B0A64-6C29-4E79-A4E3-0D7F8C1B2A33",
	},
	version = 0,
}
""".trimIndent()

    /** A Lightroom 3 era preset (process version 2010). */
    val LRTEMPLATE_LEGACY: String = """
s = {
	id = "11111111-2222-3333-4444-555555555555",
	internalName = "Old Punch",
	title = ZSTR "${'$'}${'$'}${'$'}/x=Old Punch",
	type = "Develop",
	value = {
		settings = {
			Brightness = 60,
			Clarity = 30,
			Contrast = 50,
			Exposure = 0.5,
			FillLight = 20,
			HighlightRecovery = 30,
			ProcessVersion = "5.7",
			Shadows = 10,
			Vibrance = 25,
		},
		uuid = "11111111-2222-3333-4444-555555555555",
	},
	version = 0,
}
""".trimIndent()

    /** Black and white with the grey mixer, written as child elements rather than attributes. */
    val XMP_BLACK_AND_WHITE: String = """
<?xpacket begin="﻿" id="W5M0MpCehiHzreSzNTczkc9d"?>
<x:xmpmeta xmlns:x="adobe:ns:meta/">
 <rdf:RDF xmlns:rdf="http://www.w3.org/1999/02/22-rdf-syntax-ns#">
  <rdf:Description rdf:about="" xmlns:crs="http://ns.adobe.com/camera-raw-settings/1.0/">
   <crs:ConvertToGrayscale>True</crs:ConvertToGrayscale>
   <crs:GrayMixerRed>+25</crs:GrayMixerRed>
   <crs:GrayMixerBlue>-30</crs:GrayMixerBlue>
   <crs:Contrast2012>+30</crs:Contrast2012>
   <crs:WhiteBalance>Auto</crs:WhiteBalance>
   <crs:CameraProfile>Adobe Monochrome</crs:CameraProfile>
   <crs:FutureSlider2030>+40</crs:FutureSlider2030>
  </rdf:Description>
 </rdf:RDF>
</x:xmpmeta>
<?xpacket end="w"?>
""".trimIndent()
}
