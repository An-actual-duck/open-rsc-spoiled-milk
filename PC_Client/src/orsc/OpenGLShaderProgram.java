package orsc;

import orsc.graphics.three.Renderer3DMaterialFamily;
import orsc.graphics.three.Renderer3DFrame;

import java.nio.FloatBuffer;

/*
 * RENDERER-V2 OWNER: GLSL source, shader compilation, attribute bindings, and
 * uniforms. Legacy-named light inputs are compatibility data until material and
 * lighting ownership are fully shader-native.
 */
final class OpenGLShaderProgram implements AutoCloseable {
	private static final int POSITION_ATTRIBUTE_LOCATION = 0;
	private static final int TEXTURE_COORD_ATTRIBUTE_LOCATION = 1;
	private static final int MATERIAL_COLOR_ATTRIBUTE_LOCATION = 2;
	private static final int LEGACY_LIGHT_ATTRIBUTE_LOCATION = 3;
	private static final int RAW_MATERIAL_COLOR_ATTRIBUTE_LOCATION = 4;
	private static final int BASE_LEGACY_LIGHT_ATTRIBUTE_LOCATION = 5;
	private static final int NORMAL_ATTRIBUTE_LOCATION = 6;
	private static final int MODEL_KIND_ATTRIBUTE_LOCATION = 7;
	private static final int TERRAIN_VARIATION_MASK_ATTRIBUTE_LOCATION = 8;
	private static final int TERRAIN_BLEND_COLOR_ATTRIBUTE_LOCATION = 9;
	private static final int TERRAIN_BLEND_STRENGTH_ATTRIBUTE_LOCATION = 10;
	private static final int MATERIAL_FAMILY_ATTRIBUTE_LOCATION = 11;
	private static final String FIXED_PIPELINE_VERTEX_SHADER =
		"#version 120\n"
			+ "uniform mat4 uProjectionMatrix;\n"
			+ "attribute vec3 aPosition;\n"
			+ "attribute vec2 aTexCoord;\n"
			+ "attribute vec4 aMaterialColor;\n"
			+ "attribute float aLegacyLight;\n"
			+ "attribute float aBaseLegacyLight;\n"
			+ "attribute vec3 aRawMaterialColor;\n"
			+ "varying vec2 vTexCoord;\n"
			+ "varying vec4 vMaterialColor;\n"
			+ "varying float vLegacyLight;\n"
			+ "varying float vBaseLegacyLight;\n"
			+ "varying vec3 vRawMaterialColor;\n"
			+ "void main() {\n"
			+ "\tgl_Position = uProjectionMatrix * vec4(aPosition, 1.0);\n"
			+ "\tvTexCoord = aTexCoord;\n"
			+ "\tvMaterialColor = aMaterialColor;\n"
			+ "\tvLegacyLight = aLegacyLight;\n"
			+ "\tvBaseLegacyLight = aBaseLegacyLight;\n"
			+ "\tvRawMaterialColor = aRawMaterialColor;\n"
			+ "}\n";
	private static final String FIXED_PIPELINE_FRAGMENT_SHADER =
		"#version 120\n"
		+ "uniform sampler2D uTexture;\n"
		+ "uniform int uTextureEnabled;\n"
		+ "uniform int uLightingMode;\n"
		+ "uniform float uBrightness;\n"
		+ "uniform float uContrast;\n"
		+ "uniform float uGamma;\n"
		+ "uniform float uSaturation;\n"
		+ "uniform float uFogStrength;\n"
		+ "uniform float uToneRed;\n"
		+ "uniform float uToneGreen;\n"
		+ "uniform float uToneBlue;\n"
		+ "uniform float uToneBlend;\n"
		+ "varying vec2 vTexCoord;\n"
		+ "varying vec4 vMaterialColor;\n"
		+ "varying float vLegacyLight;\n"
		+ "varying float vBaseLegacyLight;\n"
		+ "varying vec3 vRawMaterialColor;\n"
		+ "float effectiveLegacyLight(float baseLight, float combinedLight) {\n"
		+ "\tfloat fogDelta = max(0.0, combinedLight - baseLight);\n"
		+ "\treturn clamp(baseLight + fogDelta * clamp(uFogStrength, 0.0, 1.0), 0.0, 255.0);\n"
		+ "}\n"
		+ "float textureLightFactor(float light) {\n"
		+ "\tfloat clamped = clamp(light, 0.0, 255.0);\n"
		+ "\tfloat band = floor(clamped / 64.0);\n"
		+ "\tif (band < 1.0) {\n"
		+ "\t\treturn 1.0;\n"
		+ "\t}\n"
		+ "\tif (band < 2.0) {\n"
		+ "\t\treturn 216.0 / 248.0;\n"
		+ "\t}\n"
		+ "\tif (band < 3.0) {\n"
		+ "\t\treturn 184.0 / 248.0;\n"
		+ "\t}\n"
		+ "\treturn 152.0 / 248.0;\n"
		+ "}\n"
		+ "vec3 legacyFlatMaterialColor(vec3 color, float light) {\n"
		+ "\tfloat shade = 255.0 - clamp(light, 0.0, 255.0);\n"
		+ "\tvec3 channel = floor(clamp(color, 0.0, 1.0) * 255.0 + 0.0001);\n"
		+ "\tvec3 shaded = floor(channel * shade * shade / 65536.0) / 255.0;\n"
		+ "\treturn clamp(shaded * uBrightness, 0.0, 1.0);\n"
		+ "}\n"
		+ "float legacyTextureLightFactor(float light) {\n"
		+ "\tfloat band = floor(clamp(light, 0.0, 255.0) / 64.0);\n"
		+ "\tif (band < 1.0) {\n"
		+ "\t\treturn 1.0;\n"
		+ "\t}\n"
		+ "\tif (band < 2.0) {\n"
		+ "\t\treturn 216.0 / 248.0;\n"
		+ "\t}\n"
		+ "\tif (band < 3.0) {\n"
		+ "\t\treturn 184.0 / 248.0;\n"
		+ "\t}\n"
		+ "\treturn 152.0 / 248.0;\n"
		+ "}\n"
		+ "vec3 applyTone(vec3 color) {\n"
		+ "\tvec3 toned = clamp(color * vec3(uToneRed, uToneGreen, uToneBlue), 0.0, 1.0);\n"
		+ "\treturn mix(color, toned, clamp(uToneBlend, 0.0, 1.0));\n"
		+ "}\n"
		+ "vec3 applyContrast(vec3 color) {\n"
		+ "\treturn clamp((color - vec3(0.5)) * uContrast + vec3(0.5), 0.0, 1.0);\n"
		+ "}\n"
		+ "vec3 applySaturation(vec3 color) {\n"
		+ "\tfloat luminance = dot(color, vec3(0.2126, 0.7152, 0.0722));\n"
		+ "\treturn clamp(mix(vec3(luminance), color, uSaturation), 0.0, 1.0);\n"
		+ "}\n"
		+ "vec3 applyGamma(vec3 color) {\n"
		+ "\treturn pow(clamp(color, 0.0, 1.0), vec3(1.0 / max(uGamma, 0.01)));\n"
		+ "}\n"
		+ "void main() {\n"
		+ "\tfloat effectiveLight = effectiveLegacyLight(vBaseLegacyLight, vLegacyLight);\n"
		+ "\tvec4 color = uTextureEnabled != 0\n"
		+ "\t\t? vec4(vec3(textureLightFactor(effectiveLight) * uBrightness), vMaterialColor.a) * texture2D(uTexture, vTexCoord)\n"
		+ "\t\t: vec4(legacyFlatMaterialColor(vRawMaterialColor, effectiveLight), vMaterialColor.a);\n"
		+ "\tcolor.rgb = applyTone(color.rgb);\n"
		+ "\tcolor.rgb = applyContrast(color.rgb);\n"
		+ "\tcolor.rgb = applySaturation(color.rgb);\n"
		+ "\tcolor.rgb = applyGamma(color.rgb);\n"
		+ "\tgl_FragColor = color;\n"
		+ "}\n";
	private static final String RESIDENT_CHUNK_PARITY_VERTEX_SHADER =
		"#version 120\n"
			+ OpenGLGeometryShadows.VERTEX_DECLARATIONS
			+ "uniform mat4 uProjectionMatrix;\n"
			+ "uniform mat4 uWorldViewMatrix;\n"
			+ "uniform float uChunkOffsetX;\n"
			+ "uniform float uChunkOffsetZ;\n"
			+ "uniform float uTerrainWorldOffsetX;\n"
			+ "uniform float uTerrainWorldOffsetZ;\n"
			+ "attribute vec3 aPosition;\n"
			+ "attribute vec2 aTexCoord;\n"
			+ "attribute vec4 aMaterialColor;\n"
			+ "attribute vec3 aRawMaterialColor;\n"
			+ "attribute float aBaseLegacyLight;\n"
			+ "attribute vec3 aNormal;\n"
			+ "attribute float aModelKind;\n"
			+ "attribute float aMaterialFamily;\n"
			+ "attribute float aTerrainVariationMask;\n"
			+ "attribute vec3 aTerrainBlendColor;\n"
			+ "attribute float aTerrainBlendStrength;\n"
			+ "varying vec2 vTexCoord;\n"
			+ "varying vec2 vWorldXZ;\n"
			+ "varying vec2 vTerrainWorldXZ;\n"
			+ "varying vec4 vMaterialColor;\n"
			+ "varying vec3 vRawMaterialColor;\n"
			+ "varying float vBaseLegacyLight;\n"
			+ "varying vec3 vNormal;\n"
			+ "varying float vModelKind;\n"
			+ "varying float vMaterialFamily;\n"
			+ "varying float vTerrainVariationMask;\n"
			+ "varying vec3 vTerrainBlendColor;\n"
			+ "varying float vTerrainBlendStrength;\n"
			+ "varying float vCameraDepth;\n"
			+ "void main() {\n"
			+ "\tvec3 rebasedPosition = aPosition + vec3(uChunkOffsetX, 0.0, uChunkOffsetZ);\n"
			+ "\tvec4 worldPosition = vec4(rebasedPosition, 1.0);\n"
			+ OpenGLGeometryShadows.VERTEX_ASSIGNMENT
			+ "\tgl_Position = uProjectionMatrix * worldPosition;\n"
			+ "\tvTexCoord = aTexCoord;\n"
			+ "\tvWorldXZ = rebasedPosition.xz;\n"
			+ "\tvTerrainWorldXZ = rebasedPosition.xz + vec2(uTerrainWorldOffsetX, uTerrainWorldOffsetZ);\n"
			+ "\tvMaterialColor = aMaterialColor;\n"
			+ "\tvRawMaterialColor = aRawMaterialColor;\n"
			+ "\tvBaseLegacyLight = aBaseLegacyLight;\n"
			+ "\tvNormal = aNormal;\n"
			+ "\tvModelKind = aModelKind;\n"
			+ "\tvMaterialFamily = aMaterialFamily;\n"
			+ "\tvTerrainVariationMask = aTerrainVariationMask;\n"
			+ "\tvTerrainBlendColor = aTerrainBlendColor;\n"
			+ "\tvTerrainBlendStrength = aTerrainBlendStrength;\n"
			+ "\tvCameraDepth = (uWorldViewMatrix * worldPosition).z;\n"
			+ "}\n";
	private static final String RESIDENT_CHUNK_PARITY_FRAGMENT_SHADER =
		"#version 120\n"
			+ "uniform sampler2D uTexture;\n"
			+ "uniform float uBushTexelSize;\n"
			+ "uniform sampler2D uSwampTexture;\n"
			+ "uniform vec4 uSwampBounds;\n"
			+ "uniform sampler2D uSnowTexture;\n"
			+ "uniform vec4 uSnowBounds;\n"
			+ "uniform vec4 uTerrainTextureBounds;\n"
			+ "uniform sampler2D uShadowMask;\n"
			+ "uniform sampler2D uGlowMask;\n"
			+ "uniform int uTextureEnabled;\n"
			+ "uniform int uShadowMaskEnabled;\n"
			+ "uniform int uGlowMaskEnabled;\n"
			+ "uniform int uRawMaterialMode;\n"
			+ "uniform int uRemasterLightingEnabled;\n"
			+ "uniform float uLightDirectionX;\n"
			+ "uniform float uLightDirectionY;\n"
			+ "uniform float uLightDirectionZ;\n"
			+ "uniform float uLightAmbient;\n"
			+ "uniform float uLightIntensity;\n"
			+ "uniform int uFogEnabled;\n"
			+ "uniform float uFogStart;\n"
			+ "uniform float uFogEnd;\n"
			+ "uniform float uFogRed;\n"
			+ "uniform float uFogGreen;\n"
			+ "uniform float uFogBlue;\n"
			+ "uniform float uToneRed;\n"
			+ "uniform float uToneGreen;\n"
			+ "uniform float uToneBlue;\n"
			+ "uniform float uToneBlend;\n"
			+ "uniform float uBrightness;\n"
			+ "uniform float uContrast;\n"
			+ "uniform float uGamma;\n"
			+ "uniform float uSaturation;\n"
			+ "uniform float uTerrainReliefStrength;\n"
            + "uniform int uTerrainDefinitionMode;\n"
            + "uniform int uTerrainDefinitionFieldEnabled;\n"
            + "uniform sampler2D uTerrainDefinitionField;\n"
            + "uniform float uTerrainDefinitionMinX,uTerrainDefinitionMinZ,uTerrainDefinitionInvWidth,uTerrainDefinitionInvHeight;\n"
			+ "uniform float uObjectReliefStrength;\n"
			+ "uniform int uTerrainVariationEnabled;\n"
			+ "uniform float uTerrainVariationStrength;\n"
			+ "uniform float uTerrainVariationTolerance;\n"
			+ "uniform float uTerrainVariationTargetRed;\n"
			+ "uniform float uTerrainVariationTargetGreen;\n"
			+ "uniform float uTerrainVariationTargetBlue;\n"
			+ "uniform float uShadowMaskMinX;\n"
			+ "uniform float uShadowMaskMinZ;\n"
			+ "uniform float uShadowMaskInvSpanX;\n"
			+ "uniform float uShadowMaskInvSpanZ;\n"
			+ "uniform float uGlowMaskMinX;\n"
			+ "uniform float uGlowMaskMinZ;\n"
			+ "uniform float uGlowMaskInvSpanX;\n"
			+ "uniform float uGlowMaskInvSpanZ;\n"
			+ "varying vec2 vTexCoord;\n"
			+ "varying vec2 vWorldXZ;\n"
			+ "varying vec2 vTerrainWorldXZ;\n"
			+ "varying vec4 vMaterialColor;\n"
			+ "varying vec3 vRawMaterialColor;\n"
			+ "varying float vBaseLegacyLight;\n"
			+ "varying vec3 vNormal;\n"
			+ "varying float vModelKind;\n"
			+ "varying float vMaterialFamily;\n"
			+ "varying float vTerrainVariationMask;\n"
			+ "varying vec3 vTerrainBlendColor;\n"
			+ "varying float vTerrainBlendStrength;\n"
			+ "varying float vCameraDepth;\n"
			+ OpenGLGeometryShadows.FRAGMENT_SOURCE
			+ "vec3 remasterNormal() {\n"
			+ "\tfloat normalLengthSquared = dot(vNormal, vNormal);\n"
			+ "\tif (normalLengthSquared <= 0.0001) {\n"
			+ "\t\treturn vModelKind > 1.5 && vModelKind < 2.5 ? vec3(0.0, 0.0, 1.0) : vec3(0.0, 1.0, 0.0);\n"
			+ "\t}\n"
			+ "\treturn normalize(vNormal);\n"
			+ "}\n"
			+ "float wrappedDiffuse(vec3 normal, vec3 lightDirection, float wrap) {\n"
			+ "\treturn clamp((dot(normal, lightDirection) + wrap) / (1.0 + wrap), 0.0, 1.0);\n"
			+ "}\n"
			+ "float remasterDiffuse(vec3 lightDirection) {\n"
			+ "\tvec3 normal = remasterNormal();\n"
			+ "\tif (vModelKind > 0.5 && vModelKind < 1.5) {\n"
			+ "\t\t// Stored native terrain normals point down in Y-down geometry.\n"
			+ "\t\t// Reflect the physical outward normal into lighting's Y-up basis.\n"
			+ "\t\tvec3 terrainNormal = normalize(mix(vec3(0.0, 1.0, 0.0), vec3(-normal.x, normal.y, -normal.z), 0.85));\n"
			+ "\t\tfloat terrainDiffuse = wrappedDiffuse(terrainNormal, lightDirection, 0.08);\n"
			+ "\t\tfloat slopeLight = terrainDiffuse;\n"
			+ "\t\tfloat flatLight = wrappedDiffuse(vec3(0.0, 1.0, 0.0), lightDirection, 0.08);\n"
			+ "\t\t// Terrain Shading now controls sun-relative slope contrast; flat material stays stable.\n"
			+ "\t\treturn clamp(mix(flatLight, slopeLight, clamp(uTerrainReliefStrength / 8.0, 0.0, 1.1875)), 0.0, 1.0);\n"
			+ "\t}\n"
			+ "\tfloat wrapped = wrappedDiffuse(normal, lightDirection, 0.65);\n"
			+ "\tfloat twoSided = abs(dot(normal, lightDirection)) * 0.45;\n"
			+ "\tfloat skyFill = max(lightDirection.y, 0.0) * 0.20;\n"
			+ "\treturn clamp(max(wrapped, twoSided) + skyFill, 0.0, 1.0);\n"
			+ "}\n"
			+ "float remasterLightShape(float directLight) {\n"
			+ "\tfloat shaped = smoothstep(0.18, 0.92, clamp(directLight, 0.0, 1.0));\n"
			+ "\treturn shaped * shaped * (3.0 - 2.0 * shaped);\n"
			+ "}\n"
			+ "float remasterClassicShadeFactor(float diffuse, float textureWeight) {\n"
			+ "\tfloat materialFloor = mix(0.40, 0.50, textureWeight);\n"
			+ "\tfloat materialCeiling = mix(0.82, 0.90, textureWeight);\n"
			+ "\tif (vModelKind > 0.5 && vModelKind < 1.5) {\n"
			+ "\t\tvec3 lightDirection = normalize(vec3(uLightDirectionX, uLightDirectionY, uLightDirectionZ));\n"
			+ "\t\tfloat flatDiffuse = wrappedDiffuse(vec3(0.0, 1.0, 0.0), lightDirection, 0.08);\n"
			+ "\t\tfloat ambientShade = mix(materialFloor, materialCeiling, remasterLightShape(uLightAmbient));\n"
			+ "\t\tfloat flatShade = mix(materialFloor, materialCeiling, remasterLightShape(uLightAmbient + smoothstep(0.08, 0.92, flatDiffuse) * uLightIntensity));\n"
			+ "\t\t// Keep accepted flat/ambient endpoints without saturating all overhead slopes.\n"
			+ "\t\tfloat facingShade = mix(materialFloor, materialCeiling, remasterLightShape(uLightAmbient + uLightIntensity));\n"
			+ "\t\tfloat shade = diffuse <= flatDiffuse\n"
			+ "\t\t\t? mix(ambientShade, flatShade, diffuse / max(flatDiffuse, 0.0001))\n"
			+ "\t\t\t: mix(flatShade, facingShade, (diffuse - flatDiffuse) / max(1.0 - flatDiffuse, 0.0001));\n"
			+ "\t\treturn clamp(shade, materialFloor, materialCeiling);\n"
			+ "\t}\n"
			+ "\tfloat shaped = remasterLightShape(uLightAmbient + diffuse * uLightIntensity);\n"
			+ "\treturn mix(materialFloor, materialCeiling, shaped);\n"
			+ "}\n"
            + "float classicTerrainRelief(float legacy) {\n"
            + "  float detail=smoothstep(28.0,196.0,clamp(legacy,0.0,255.0));\n"
            + "  float relief=mix(1.08,0.84,detail);\n"
            + "  float strength=clamp(uTerrainReliefStrength,0.0,9.5);\n"
            + "  return clamp(mix(1.0,relief,min(strength,4.5)),0.35,1.25)*pow(relief,max(strength-4.5,0.0));\n"
            + "}\n"
            + "float terrainDefinitionFactor() {\n"
            + "  if(uTerrainDefinitionMode==0 || !(vModelKind>0.5 && vModelKind<1.5)) return 1.0;\n"
            + "  vec3 normal=remasterNormal();\n"
            + "  float slope=clamp(length(normal.xz)*4.0,0.0,1.0);\n"
            + "  // Native flat diffuse is -24 on the existing 96-light base. Normalize\n"
            + "  // that reference so restoration does not recolor all flat ground.\n"
            + "  float factor=mix(1.0,clamp(classicTerrainRelief(vBaseLegacyLight)/max(classicTerrainRelief(72.0),0.01),0.60,1.35),slope);\n"
            + "  if(uTerrainDefinitionMode>=2 && uTerrainDefinitionFieldEnabled!=0) {\n"
            + "    vec2 uv=(vShadowWorldPosition.xz/128.0-vec2(uTerrainDefinitionMinX,uTerrainDefinitionMinZ)+vec2(0.5))*vec2(uTerrainDefinitionInvWidth,uTerrainDefinitionInvHeight);\n"
            + "    if(min(uv.x,uv.y)>=0.0 && max(uv.x,uv.y)<=1.0) {\n"
            + "      vec4 field=texture2D(uTerrainDefinitionField,uv);\n"
            + "      float strength=clamp(uTerrainReliefStrength/2.0,0.0,1.5)*field.a;\n"
            + "      if(uTerrainDefinitionMode==2) factor*=1.0-field.r*0.22*strength;\n"
            + "      else factor*=1.0-clamp((field.g*255.0-128.0)/127.0,-1.0,1.0)*0.12*strength;\n"
            + "    }\n"
            + "  }\n"
            + "  return clamp(factor,0.5,1.4);\n"
            + "}\n"
			+ "float remasterLocalReliefFactor() {\n"
			+ "\tif (uRemasterLightingEnabled != 0 && vModelKind > 0.5 && vModelKind < 1.5) return 1.0;\n"
			+ "\tfloat legacyDetail = smoothstep(28.0, 196.0, clamp(vBaseLegacyLight, 0.0, 255.0));\n"
			+ "\tfloat detailFloor = vModelKind > 0.5 && vModelKind < 1.5 ? 0.84 : 0.89;\n"
			+ "\tfloat detailCeiling = vModelKind > 0.5 && vModelKind < 1.5 ? 1.08 : 1.04;\n"
			+ "\tfloat reliefFactor = mix(detailCeiling, detailFloor, legacyDetail);\n"
			+ "\tfloat reliefStrength = vModelKind > 0.5 && vModelKind < 1.5\n"
			+ "\t\t? uTerrainReliefStrength : uObjectReliefStrength;\n"
			+ "\tfloat boundedStrength = clamp(reliefStrength, 0.0, 9.5);\n"
			+ "\tfloat legacyStrength = min(boundedStrength, 4.5);\n"
			+ "\tfloat factor = clamp(mix(1.0, reliefFactor, legacyStrength), 0.35, 1.25);\n"
			+ "\tfactor *= pow(reliefFactor, max(boundedStrength - 4.5, 0.0));\n"
			+ "\treturn clamp(factor, 0.12, 1.85);\n"
			+ "}\n"
			+ "float terrainVariationHash(vec2 position) {\n"
			+ "\treturn fract(sin(dot(position, vec2(127.1, 311.7))) * 43758.5453123);\n"
			+ "}\n"
			+ "float terrainVariationNoise(vec2 position) {\n"
			+ "\tvec2 tile = floor(position);\n"
			+ "\tvec2 fraction = fract(position);\n"
			+ "\tfraction = fraction * fraction * (3.0 - 2.0 * fraction);\n"
			+ "\tfloat a = terrainVariationHash(tile);\n"
			+ "\tfloat b = terrainVariationHash(tile + vec2(1.0, 0.0));\n"
			+ "\tfloat c = terrainVariationHash(tile + vec2(0.0, 1.0));\n"
			+ "\tfloat d = terrainVariationHash(tile + vec2(1.0, 1.0));\n"
			+ "\treturn mix(mix(a, b, fraction.x), mix(c, d, fraction.x), fraction.y);\n"
			+ "}\n"
			+ "vec3 applyTargetedTerrainVariation(vec3 color) {\n"
			+ "\tif (uTerrainVariationEnabled == 0 || mod(floor(vTerrainVariationMask + 0.5), 128.0) < 0.5 || uTextureEnabled != 0 || uRawMaterialMode != 0 || !(vModelKind > 0.5 && vModelKind < 1.5)) {\n"
			+ "\t\treturn color;\n"
			+ "\t}\n"
			+ "\tvec3 target = vec3(uTerrainVariationTargetRed, uTerrainVariationTargetGreen, uTerrainVariationTargetBlue);\n"
			+ "\tfloat match = 1.0 - smoothstep(uTerrainVariationTolerance, uTerrainVariationTolerance * 2.0, distance(vRawMaterialColor, target));\n"
			+ "\tif (match <= 0.001) {\n"
			+ "\t\treturn color;\n"
			+ "\t}\n"
			+ "\tvec2 terrainPoint = vTerrainWorldXZ / 128.0;\n"
			+ "\tfloat shortDetail = terrainVariationNoise(terrainPoint * 1.35 + vec2(11.7, 3.2));\n"
			+ "\tfloat midDetail = terrainVariationNoise(terrainPoint / 1.55);\n"
			+ "\tfloat broadDrift = terrainVariationNoise(terrainPoint / 5.5);\n"
			+ "\tfloat valueShift = ((shortDetail - 0.5) * 0.55 + (midDetail - 0.5) * 0.70 + (broadDrift - 0.5) * 0.20) * uTerrainVariationStrength * match;\n"
			+ "\tfloat hueShift = (terrainVariationNoise((terrainPoint + vec2(19.1, 4.7)) / 2.75) - 0.5) * uTerrainVariationStrength * match;\n"
			+ "\tvec3 varied = color * (1.0 + valueShift);\n"
			+ "\tvaried += vec3(hueShift * 0.035, hueShift * 0.015, -hueShift * 0.020);\n"
			+ "\treturn clamp(mix(color, varied, match), 0.0, 1.0);\n"
			+ "}\n"
			+ "vec3 applyTone(vec3 color) {\n"
			+ "\tvec3 toned = clamp(color * vec3(uToneRed, uToneGreen, uToneBlue), 0.0, 1.0);\n"
			+ "\treturn mix(color, toned, clamp(uToneBlend, 0.0, 1.0));\n"
			+ "}\n"
			+ "vec3 applyContrast(vec3 color) {\n"
			+ "\treturn clamp((color - vec3(0.5)) * uContrast + vec3(0.5), 0.0, 1.0);\n"
			+ "}\n"
			+ "vec3 applySaturation(vec3 color) {\n"
			+ "\tfloat luminance = dot(color, vec3(0.2126, 0.7152, 0.0722));\n"
			+ "\treturn clamp(mix(vec3(luminance), color, uSaturation), 0.0, 1.0);\n"
			+ "}\n"
			+ "vec3 applyGamma(vec3 color) {\n"
			+ "\treturn pow(clamp(color, 0.0, 1.0), vec3(1.0 / max(uGamma, 0.01)));\n"
			+ "}\n"
			+ "float distanceFogAmount() {\n"
			+ "\tif (uFogEnabled == 0) {\n"
			+ "\t\treturn 0.0;\n"
			+ "\t}\n"
			+ "\tfloat fogRange = max(1.0, uFogEnd - uFogStart);\n"
			+ "\tfloat fogStart = max(0.0, uFogStart - fogRange * 0.42);\n"
			+ "\tfloat visualRange = max(1.0, (uFogEnd - fogStart) * 0.96);\n"
			+ "\tfloat distanceIntoFog = max(0.0, vCameraDepth - fogStart);\n"
			+ "\tfloat fogT = clamp(distanceIntoFog / visualRange, 0.0, 1.0);\n"
			+ "\treturn smoothstep(0.0, 1.0, fogT);\n"
			+ "}\n"
			+ "vec4 projectTerrain(sampler2D surface, vec4 center, vec4 bounds) {\n"
			+ "    vec2 sideNormal = abs(vNormal.xz) / max(length(vNormal), 0.0001);\n"
			+ "    float sideBlend = smoothstep(0.45, 0.80, length(sideNormal));\n"
			+ "    if (sideBlend <= 0.0) return center;\n"
			+ "    vec3 p = vec3(vTerrainWorldXZ.x, -vShadowWorldPosition.y, vTerrainWorldXZ.y) / 128.0;\n"
			+ "    vec2 uX = mix(bounds.xy, bounds.zw, fract(p.zy));\n"
			+ "    vec2 uZ = mix(bounds.xy, bounds.zw, fract(p.xy));\n"
			+ "    vec2 w = sideNormal * sideNormal;\n"
			+ "    vec4 side = mix(texture2D(surface, uX), texture2D(surface, uZ), w.y / (w.x + w.y));\n"
			+ "    return mix(center, side, sideBlend);\n"
			+ "}\n"
			+ "vec4 maskBits(float bits) {\n"
			+ "    return mod(floor(bits / vec4(1.0, 2.0, 4.0, 8.0)), 2.0);\n"
			+ "}\n"
			+ "float terrainFade(vec4 sides, vec4 corners) {\n"
			+ "    float amount = 1.0 - (1.0 - max(sides.x, sides.y)) * (1.0 - max(sides.z, sides.w));\n"
			+ "    return max(amount, max(max(corners.x, corners.y), max(corners.z, corners.w)));\n"
			+ "}\n"
			+ "vec3 applyTerrainTransitionBlend(vec3 color, inout float textureWeight) {\n"
			+ "\tfloat transitionMask = mod(floor(vTerrainVariationMask + 0.5), 128.0);\n"
			+ "\tif (uTerrainVariationEnabled == 0 || transitionMask < 0.5 || uRawMaterialMode != 0 || !(vModelKind > 0.5 && vModelKind < 1.5)) {\n"
			+ "\t\treturn color;\n"
			+ "\t}\n"
			+ "    if (transitionMask == 3.0) return color;\n"
			+ "\tif (transitionMask > 1.5) {\n"
			+ "\t\tfloat edges = mod(floor(transitionMask * 0.25), 16.0);\n"
			+ "\t\tif (edges < 0.5 && transitionMask < 64.0) return color;\n"
			+ "\t\tvec2 tile = fract(vTerrainWorldXZ / 128.0);\n"
			+ "\t\tvec4 distances = vec4(tile.x, 1.0 - tile.x, tile.y, 1.0 - tile.y);\n"
			+ "        vec4 fade = (1.0 - smoothstep(vec4(0.0), vec4(0.50), distances)) * maskBits(edges);\n"
			+ "        float masks = floor(vTerrainBlendStrength + 0.5);\n"
			+ "        vec4 rounded = vec4(0.0);\n"
			+ "        if (transitionMask >= 64.0) {\n"
			+ "            vec4 radii = vec4(length(tile), length(vec2(1.0 - tile.x, tile.y)), length(1.0 - tile), length(vec2(tile.x, 1.0 - tile.y)));\n"
			+ "            rounded = (1.0 - smoothstep(vec4(0.0), vec4(0.50), radii)) * maskBits(masks);\n"
			+ "        }\n"
			+ "        float amount = terrainFade(fade, rounded);\n"
			+ "        color = mix(color, vTerrainBlendColor, amount);\n"
			+ "        textureWeight *= 1.0 - amount;\n"
			+ "        if (masks >= 16.0 && uSnowBounds.z > uSnowBounds.x) {\n"
			+ "            // Each diagonal borrows a slot from an inactive side (see World.textureFeather).\n"
			+ "            vec4 snow = maskBits(floor(masks / 16.0));\n"
			+ "            float cover = terrainFade(fade * snow, rounded * snow.xzyw);\n"
			+ "            if (cover > 0.0) {\n"
			+ "                vec2 uv = mix(uSnowBounds.xy, uSnowBounds.zw, tile);\n"
			+ "                vec4 powder = projectTerrain(uSnowTexture, texture2D(uSnowTexture, uv), uSnowBounds);\n"
			+ "                color = mix(color, powder.rgb, cover);\n"
			+ "                textureWeight = mix(textureWeight, 1.0, cover);\n"
			+ "            }\n"
			+ "        }\n"
			+ "        return color;\n"
			+ "\t}\n"
			+ "\tif (uTextureEnabled != 0) return color;\n"
			+ "\treturn mix(color, vTerrainBlendColor, clamp(vTerrainBlendStrength, 0.0, 1.0));\n"
			+ "}\n"
			+ "float terrainShadowMaskAlpha() {\n"
			+ "\tif (uShadowMaskEnabled == 0 || !(vModelKind > 0.5 && vModelKind < 1.5)) {\n"
			+ "\t\treturn 0.0;\n"
			+ "\t}\n"
			+ "\tvec2 uv = vec2((vWorldXZ.x - uShadowMaskMinX) * uShadowMaskInvSpanX,\n"
			+ "\t\t(vWorldXZ.y - uShadowMaskMinZ) * uShadowMaskInvSpanZ);\n"
			+ "\tif (uv.x < 0.0 || uv.x > 1.0 || uv.y < 0.0 || uv.y > 1.0) {\n"
			+ "\t\treturn 0.0;\n"
			+ "\t}\n"
			+ "\treturn clamp(texture2D(uShadowMask, uv).a, 0.0, 0.70);\n"
			+ "}\n"
			+ "vec3 remasterGlowColor() {\n"
			+ "\tif (uGlowMaskEnabled == 0) {\n"
			+ "\t\treturn vec3(0.0);\n"
			+ "\t}\n"
			+ "\tvec2 uv = vec2((vWorldXZ.x - uGlowMaskMinX) * uGlowMaskInvSpanX,\n"
			+ "\t\t(vWorldXZ.y - uGlowMaskMinZ) * uGlowMaskInvSpanZ);\n"
			+ "\tif (uv.x < 0.0 || uv.x > 1.0 || uv.y < 0.0 || uv.y > 1.0) {\n"
			+ "\t\treturn vec3(0.0);\n"
			+ "\t}\n"
			+ "\treturn texture2D(uGlowMask, uv).rgb;\n"
			+ "}\n"
			+ "vec4 worldTextureSample() {\n"
			+ "  vec4 center = texture2D(uTexture, vTexCoord);\n"
			+ "  // Water mixes before lighting. The red channel meets adjoining corners;\n"
			+ "  // the green channel preserves the painted color in the middle of a tile.\n"
			+ "  if (abs(vTerrainVariationMask - 3.0) < 0.5 && uSwampBounds.z > uSwampBounds.x) {\n"
			+ "    vec2 tile = fract(vTerrainWorldXZ / 128.0);\n"
			+ "    vec2 edge = min(tile, 1.0 - tile);\n"
			+ "    float influence = uTerrainVariationEnabled == 0 ? 1.0 : smoothstep(0.0, 0.48, min(edge.x, edge.y));\n"
			+ "    float amount = mix(vTerrainBlendColor.r, vTerrainBlendColor.g, influence);\n"
			+ "    vec2 uv = mix(uSwampBounds.xy, uSwampBounds.zw, tile);\n"
			+ "    vec4 marsh = texture2D(uSwampTexture, uv);\n"
			+ "    return mix(projectTerrain(uTexture, center, uTerrainTextureBounds),\n"
			+ "               projectTerrain(uSwampTexture, marsh, uSwampBounds), amount);\n"
			+ "  }\n"
			+ "  if (vTerrainVariationMask >= 127.5 && vModelKind > 0.5 && vModelKind < 1.5) {\n"
			+ "    return projectTerrain(uTexture, center, uTerrainTextureBounds);\n"
			+ "  }\n"
			+ "  if (abs(vMaterialFamily - " + Renderer3DMaterialFamily.BUSH.getShaderId() + ".0) > 0.5 || uBushTexelSize <= 0.0) return center;\n"
			+ "  vec2 footprint = fwidth(vTexCoord) / uBushTexelSize;\n"
			+ "  float strength = smoothstep(1.15, 2.90, max(footprint.x, footprint.y));\n"
			+ "  if (strength <= 0.0 || center.a <= 0.0) return center;\n"
			+ "  // One texel stays within the desktop atlas padding. Preserve the original alpha test.\n"
			+ "  vec2 extent = min(footprint * 0.32, vec2(1.0)) * uBushTexelSize;\n"
			+ "  vec4 a = texture2D(uTexture, vTexCoord + extent);\n"
			+ "  vec4 b = texture2D(uTexture, vTexCoord - extent);\n"
			+ "  vec4 c = texture2D(uTexture, vTexCoord + vec2(extent.x, -extent.y));\n"
			+ "  vec4 d = texture2D(uTexture, vTexCoord + vec2(-extent.x, extent.y));\n"
			+ "  float weight = center.a + a.a + b.a + c.a + d.a;\n"
			+ "  vec3 mean = (center.rgb * center.a + a.rgb * a.a + b.rgb * b.a + c.rgb * c.a + d.rgb * d.a) / weight;\n"
			+ "  center.rgb = mix(center.rgb, mean, strength);\n"
			+ "  return center;\n"
			+ "}\n"
			+ "void main() {\n"
			+ "\tvec4 color;\n"
			+ "\tif (uRawMaterialMode != 0) {\n"
			+ "\t\tcolor = uTextureEnabled != 0\n"
			+ "\t\t\t? worldTextureSample()\n"
			+ "\t\t\t: vec4(vRawMaterialColor, vMaterialColor.a);\n"
			+ "\t} else {\n"
			+ "\t\tcolor = uTextureEnabled != 0\n"
			+ "\t\t\t? worldTextureSample() * vMaterialColor\n"
			+ "\t\t\t: vMaterialColor;\n"
			+ "\t}\n"
			+ "\tif (uRemasterLightingEnabled != 0) {\n"
			+ "\t\tvec3 lightDirection = normalize(vec3(uLightDirectionX, uLightDirectionY, uLightDirectionZ));\n"
			+ "\t\tfloat diffuse = remasterDiffuse(lightDirection) * geometryShadowVisibility();\n"
			+ "\t\tfloat textureWeight = uTextureEnabled != 0 ? 1.0 : 0.0;\n"
			+ "\t\tcolor.rgb = applyTerrainTransitionBlend(color.rgb, textureWeight);\n"
			+ "\t\tcolor.rgb = applyTargetedTerrainVariation(color.rgb);\n"
			+ "\t\tcolor.rgb *= remasterClassicShadeFactor(diffuse, textureWeight);\n"
			+ "\t\tcolor.rgb *= 1.0 - terrainShadowMaskAlpha();\n"
            + "\t\tcolor.rgb *= terrainDefinitionFactor();\n"
			+ "\t\tcolor.rgb = clamp(color.rgb + remasterGlowColor(), 0.0, 1.0);\n"
			+ "\t}\n"
			+ "\tif (uRawMaterialMode == 0) {\n"
			+ "\t\tcolor.rgb *= remasterLocalReliefFactor();\n"
			+ "\t}\n"
			+ "\tcolor.rgb *= uBrightness;\n"
			+ "\tcolor.rgb = applyTone(color.rgb);\n"
			+ "\tcolor.rgb = applyContrast(color.rgb);\n"
			+ "\tcolor.rgb = applySaturation(color.rgb);\n"
			+ "\tcolor.rgb = applyGamma(color.rgb);\n"
			+ "\tif (uFogEnabled != 0) {\n"
			+ "\t\tcolor.rgb = mix(color.rgb, vec3(uFogRed, uFogGreen, uFogBlue), distanceFogAmount());\n"
			+ "\t}\n"
			+ "\tgl_FragColor = color;\n"
			+ "}\n";

	private final LwjglBindings gl;
	private final int programId;
	private final int geometryShadowEnabledUniform, nearGeometrySamplerUniform, farGeometrySamplerUniform, previousFarGeometrySamplerUniform;
	private final int geometryShadowWorldOffsetXUniform, geometryShadowWorldOffsetZUniform;
	private final int projectionMatrixUniformLocation;
	private final int worldViewMatrixUniformLocation;
	private final int chunkOffsetXUniformLocation;
	private final int chunkOffsetZUniformLocation;
	private final int terrainWorldOffsetXUniformLocation;
	private final int terrainWorldOffsetZUniformLocation;
	private final int textureUniformLocation;
	private final int bushTexelSizeUniform;
	private final int terrainTextureBoundsUniform, snowBoundsUniform, swampBoundsUniform;
	private final int shadowMaskUniformLocation;
	private final int glowMaskUniformLocation;
	private final int textureEnabledUniformLocation;
	private final int shadowMaskEnabledUniformLocation;
	private final int glowMaskEnabledUniformLocation;
	private final int rawMaterialModeUniformLocation;
	private final int remasterLightingEnabledUniformLocation;
	private final int lightDirectionXUniformLocation;
	private final int lightDirectionYUniformLocation;
	private final int lightDirectionZUniformLocation;
	private final int lightAmbientUniformLocation;
	private final int lightIntensityUniformLocation;
	private final int lightingModeUniformLocation;
	private final int brightnessUniformLocation;
	private final int contrastUniformLocation;
	private final int gammaUniformLocation;
	private final int saturationUniformLocation;
	private final int fogStrengthUniformLocation;
	private final int toneRedUniformLocation;
	private final int toneGreenUniformLocation;
	private final int toneBlueUniformLocation;
	private final int toneBlendUniformLocation;
	private final int terrainReliefStrengthUniformLocation;
	private final int objectReliefStrengthUniformLocation;
	private final int terrainVariationEnabledUniformLocation;
	private final int terrainVariationStrengthUniformLocation;
	private final int terrainVariationToleranceUniformLocation;
	private final int terrainVariationTargetRedUniformLocation;
	private final int terrainVariationTargetGreenUniformLocation;
	private final int terrainVariationTargetBlueUniformLocation;
	private final int shadowMaskMinXUniformLocation;
	private final int shadowMaskMinZUniformLocation;
	private final int shadowMaskInvSpanXUniformLocation;
	private final int shadowMaskInvSpanZUniformLocation;
	private final int glowMaskMinXUniformLocation;
	private final int glowMaskMinZUniformLocation;
	private final int glowMaskInvSpanXUniformLocation;
	private final int glowMaskInvSpanZUniformLocation;
	private final int fogEnabledUniformLocation;
	private final int fogStartUniformLocation;
	private final int fogEndUniformLocation;
	private final int fogRedUniformLocation;
	private final int fogGreenUniformLocation;
	private final int fogBlueUniformLocation;
	private boolean closed;

	private OpenGLShaderProgram(
		LwjglBindings gl,
		int programId,
		int projectionMatrixUniformLocation,
		int worldViewMatrixUniformLocation,
		int textureUniformLocation,
		int shadowMaskUniformLocation,
		int glowMaskUniformLocation,
		int textureEnabledUniformLocation,
		int shadowMaskEnabledUniformLocation,
		int glowMaskEnabledUniformLocation,
		int rawMaterialModeUniformLocation,
		int remasterLightingEnabledUniformLocation,
		int lightDirectionXUniformLocation,
		int lightDirectionYUniformLocation,
		int lightDirectionZUniformLocation,
		int lightAmbientUniformLocation,
		int lightIntensityUniformLocation,
		int lightingModeUniformLocation,
		int brightnessUniformLocation,
		int contrastUniformLocation,
		int gammaUniformLocation,
		int saturationUniformLocation,
		int fogStrengthUniformLocation,
		int toneRedUniformLocation,
		int toneGreenUniformLocation,
		int toneBlueUniformLocation,
		int toneBlendUniformLocation,
		int terrainReliefStrengthUniformLocation,
		int objectReliefStrengthUniformLocation,
		int terrainVariationEnabledUniformLocation,
		int terrainVariationStrengthUniformLocation,
		int terrainVariationToleranceUniformLocation,
		int terrainVariationTargetRedUniformLocation,
		int terrainVariationTargetGreenUniformLocation,
		int terrainVariationTargetBlueUniformLocation,
		int shadowMaskMinXUniformLocation,
		int shadowMaskMinZUniformLocation,
		int shadowMaskInvSpanXUniformLocation,
		int shadowMaskInvSpanZUniformLocation,
		int glowMaskMinXUniformLocation,
		int glowMaskMinZUniformLocation,
		int glowMaskInvSpanXUniformLocation,
		int glowMaskInvSpanZUniformLocation,
		int fogEnabledUniformLocation,
		int fogStartUniformLocation,
		int fogEndUniformLocation,
		int fogRedUniformLocation,
		int fogGreenUniformLocation,
		int fogBlueUniformLocation) throws Exception {
		this.gl = gl;
		this.programId = programId;
		geometryShadowEnabledUniform = gl.glGetUniformLocation(programId, "uGeometryShadows");
		geometryShadowWorldOffsetXUniform = gl.glGetUniformLocation(programId, "uGeometryShadowWorldOffsetX");
		geometryShadowWorldOffsetZUniform = gl.glGetUniformLocation(programId, "uGeometryShadowWorldOffsetZ");
		nearGeometrySamplerUniform = gl.glGetUniformLocation(programId, "uNearGeometryShadow");
		farGeometrySamplerUniform = gl.glGetUniformLocation(programId, "uFarGeometryShadowMap");
        previousFarGeometrySamplerUniform = gl.glGetUniformLocation(programId, "uPreviousFarGeometryShadowMap");
		this.projectionMatrixUniformLocation = projectionMatrixUniformLocation;
		this.worldViewMatrixUniformLocation = worldViewMatrixUniformLocation;
		this.chunkOffsetXUniformLocation =
			gl.glGetUniformLocation(programId, "uChunkOffsetX");
		this.chunkOffsetZUniformLocation =
			gl.glGetUniformLocation(programId, "uChunkOffsetZ");
		this.terrainWorldOffsetXUniformLocation =
			gl.glGetUniformLocation(programId, "uTerrainWorldOffsetX");
		this.terrainWorldOffsetZUniformLocation =
			gl.glGetUniformLocation(programId, "uTerrainWorldOffsetZ");
		this.textureUniformLocation = textureUniformLocation;
		bushTexelSizeUniform = gl.glGetUniformLocation(programId, "uBushTexelSize");
		snowBoundsUniform = gl.glGetUniformLocation(programId, "uSnowBounds");
		swampBoundsUniform = gl.glGetUniformLocation(programId, "uSwampBounds");
		terrainTextureBoundsUniform = gl.glGetUniformLocation(programId, "uTerrainTextureBounds");
		this.shadowMaskUniformLocation = shadowMaskUniformLocation;
		this.glowMaskUniformLocation = glowMaskUniformLocation;
		this.textureEnabledUniformLocation = textureEnabledUniformLocation;
		this.shadowMaskEnabledUniformLocation = shadowMaskEnabledUniformLocation;
		this.glowMaskEnabledUniformLocation = glowMaskEnabledUniformLocation;
		this.rawMaterialModeUniformLocation = rawMaterialModeUniformLocation;
		this.remasterLightingEnabledUniformLocation = remasterLightingEnabledUniformLocation;
		this.lightDirectionXUniformLocation = lightDirectionXUniformLocation;
		this.lightDirectionYUniformLocation = lightDirectionYUniformLocation;
		this.lightDirectionZUniformLocation = lightDirectionZUniformLocation;
		this.lightAmbientUniformLocation = lightAmbientUniformLocation;
		this.lightIntensityUniformLocation = lightIntensityUniformLocation;
		this.lightingModeUniformLocation = lightingModeUniformLocation;
		this.brightnessUniformLocation = brightnessUniformLocation;
		this.contrastUniformLocation = contrastUniformLocation;
		this.gammaUniformLocation = gammaUniformLocation;
		this.saturationUniformLocation = saturationUniformLocation;
		this.fogStrengthUniformLocation = fogStrengthUniformLocation;
		this.toneRedUniformLocation = toneRedUniformLocation;
		this.toneGreenUniformLocation = toneGreenUniformLocation;
		this.toneBlueUniformLocation = toneBlueUniformLocation;
		this.toneBlendUniformLocation = toneBlendUniformLocation;
		this.terrainReliefStrengthUniformLocation = terrainReliefStrengthUniformLocation;
		this.objectReliefStrengthUniformLocation = objectReliefStrengthUniformLocation;
		this.terrainVariationEnabledUniformLocation = terrainVariationEnabledUniformLocation;
		this.terrainVariationStrengthUniformLocation = terrainVariationStrengthUniformLocation;
		this.terrainVariationToleranceUniformLocation = terrainVariationToleranceUniformLocation;
		this.terrainVariationTargetRedUniformLocation = terrainVariationTargetRedUniformLocation;
		this.terrainVariationTargetGreenUniformLocation = terrainVariationTargetGreenUniformLocation;
		this.terrainVariationTargetBlueUniformLocation = terrainVariationTargetBlueUniformLocation;
		this.shadowMaskMinXUniformLocation = shadowMaskMinXUniformLocation;
		this.shadowMaskMinZUniformLocation = shadowMaskMinZUniformLocation;
		this.shadowMaskInvSpanXUniformLocation = shadowMaskInvSpanXUniformLocation;
		this.shadowMaskInvSpanZUniformLocation = shadowMaskInvSpanZUniformLocation;
		this.glowMaskMinXUniformLocation = glowMaskMinXUniformLocation;
		this.glowMaskMinZUniformLocation = glowMaskMinZUniformLocation;
		this.glowMaskInvSpanXUniformLocation = glowMaskInvSpanXUniformLocation;
		this.glowMaskInvSpanZUniformLocation = glowMaskInvSpanZUniformLocation;
		this.fogEnabledUniformLocation = fogEnabledUniformLocation;
		this.fogStartUniformLocation = fogStartUniformLocation;
		this.fogEndUniformLocation = fogEndUniformLocation;
		this.fogRedUniformLocation = fogRedUniformLocation;
		this.fogGreenUniformLocation = fogGreenUniformLocation;
		this.fogBlueUniformLocation = fogBlueUniformLocation;
	}

	static OpenGLShaderProgram createProjectedWorld(LwjglBindings gl) throws Exception {
		int vertexShader = compileShader(gl, gl.GL_VERTEX_SHADER, FIXED_PIPELINE_VERTEX_SHADER);
		int fragmentShader = 0;
		int program = 0;
		try {
			fragmentShader = compileShader(gl, gl.GL_FRAGMENT_SHADER, FIXED_PIPELINE_FRAGMENT_SHADER);
			program = gl.glCreateProgram();
			gl.glAttachShader(program, vertexShader);
			gl.glAttachShader(program, fragmentShader);
			gl.glBindAttribLocation(program, POSITION_ATTRIBUTE_LOCATION, "aPosition");
			gl.glBindAttribLocation(program, TEXTURE_COORD_ATTRIBUTE_LOCATION, "aTexCoord");
			gl.glBindAttribLocation(program, MATERIAL_COLOR_ATTRIBUTE_LOCATION, "aMaterialColor");
			gl.glBindAttribLocation(program, LEGACY_LIGHT_ATTRIBUTE_LOCATION, "aLegacyLight");
			gl.glBindAttribLocation(program, RAW_MATERIAL_COLOR_ATTRIBUTE_LOCATION, "aRawMaterialColor");
			gl.glBindAttribLocation(program, BASE_LEGACY_LIGHT_ATTRIBUTE_LOCATION, "aBaseLegacyLight");
			gl.glLinkProgram(program);
			if (gl.glGetProgrami(program, gl.GL_LINK_STATUS) == 0) {
				String log = gl.glGetProgramInfoLog(program);
				throw new IllegalStateException("shader link failed: " + log);
			}
			OpenGLShaderProgram shaderProgram =
				new OpenGLShaderProgram(
					gl,
					program,
					gl.glGetUniformLocation(program, "uProjectionMatrix"),
					-1,
					gl.glGetUniformLocation(program, "uTexture"),
					-1,
					-1,
					gl.glGetUniformLocation(program, "uTextureEnabled"),
					-1,
					-1,
					-1,
					-1,
					-1,
					-1,
					-1,
					-1,
					-1,
					gl.glGetUniformLocation(program, "uLightingMode"),
						gl.glGetUniformLocation(program, "uBrightness"),
						gl.glGetUniformLocation(program, "uContrast"),
						gl.glGetUniformLocation(program, "uGamma"),
						gl.glGetUniformLocation(program, "uSaturation"),
						gl.glGetUniformLocation(program, "uFogStrength"),
					gl.glGetUniformLocation(program, "uToneRed"),
					gl.glGetUniformLocation(program, "uToneGreen"),
					gl.glGetUniformLocation(program, "uToneBlue"),
					gl.glGetUniformLocation(program, "uToneBlend"),
					-1,
					-1,
					-1,
					-1,
					-1,
					-1,
					-1,
					-1,
					-1,
					-1,
					-1,
					-1,
					-1,
					-1,
					-1,
					-1,
					-1,
					-1,
					-1,
					-1,
					-1,
					-1);
			program = 0;
			return shaderProgram;
		} finally {
			if (program != 0) {
				gl.glDeleteProgram(program);
			}
			if (fragmentShader != 0) {
				gl.glDeleteShader(fragmentShader);
			}
			if (vertexShader != 0) {
				gl.glDeleteShader(vertexShader);
			}
		}
	}

	static OpenGLShaderProgram createResidentChunkParity(LwjglBindings gl) throws Exception {
		int vertexShader = compileShader(gl, gl.GL_VERTEX_SHADER, RESIDENT_CHUNK_PARITY_VERTEX_SHADER);
		int fragmentShader = 0;
		int program = 0;
		try {
			fragmentShader = compileShader(gl, gl.GL_FRAGMENT_SHADER, RESIDENT_CHUNK_PARITY_FRAGMENT_SHADER);
			program = gl.glCreateProgram();
			gl.glAttachShader(program, vertexShader);
			gl.glAttachShader(program, fragmentShader);
			gl.glBindAttribLocation(program, POSITION_ATTRIBUTE_LOCATION, "aPosition");
			gl.glBindAttribLocation(program, TEXTURE_COORD_ATTRIBUTE_LOCATION, "aTexCoord");
			gl.glBindAttribLocation(program, MATERIAL_COLOR_ATTRIBUTE_LOCATION, "aMaterialColor");
			gl.glBindAttribLocation(program, RAW_MATERIAL_COLOR_ATTRIBUTE_LOCATION, "aRawMaterialColor");
			gl.glBindAttribLocation(program, BASE_LEGACY_LIGHT_ATTRIBUTE_LOCATION, "aBaseLegacyLight");
			gl.glBindAttribLocation(program, NORMAL_ATTRIBUTE_LOCATION, "aNormal");
			gl.glBindAttribLocation(program, MODEL_KIND_ATTRIBUTE_LOCATION, "aModelKind");
			gl.glBindAttribLocation(program, MATERIAL_FAMILY_ATTRIBUTE_LOCATION, "aMaterialFamily");
			gl.glBindAttribLocation(program, TERRAIN_VARIATION_MASK_ATTRIBUTE_LOCATION, "aTerrainVariationMask");
			gl.glBindAttribLocation(program, TERRAIN_BLEND_COLOR_ATTRIBUTE_LOCATION, "aTerrainBlendColor");
			gl.glBindAttribLocation(program, TERRAIN_BLEND_STRENGTH_ATTRIBUTE_LOCATION, "aTerrainBlendStrength");
			gl.glLinkProgram(program);
			if (gl.glGetProgrami(program, gl.GL_LINK_STATUS) == 0) {
				String log = gl.glGetProgramInfoLog(program);
				throw new IllegalStateException("shader link failed: " + log);
			}
			OpenGLShaderProgram shaderProgram =
				new OpenGLShaderProgram(
					gl,
					program,
					gl.glGetUniformLocation(program, "uProjectionMatrix"),
					gl.glGetUniformLocation(program, "uWorldViewMatrix"),
					gl.glGetUniformLocation(program, "uTexture"),
					gl.glGetUniformLocation(program, "uShadowMask"),
					gl.glGetUniformLocation(program, "uGlowMask"),
					gl.glGetUniformLocation(program, "uTextureEnabled"),
					gl.glGetUniformLocation(program, "uShadowMaskEnabled"),
					gl.glGetUniformLocation(program, "uGlowMaskEnabled"),
					gl.glGetUniformLocation(program, "uRawMaterialMode"),
					gl.glGetUniformLocation(program, "uRemasterLightingEnabled"),
					gl.glGetUniformLocation(program, "uLightDirectionX"),
					gl.glGetUniformLocation(program, "uLightDirectionY"),
					gl.glGetUniformLocation(program, "uLightDirectionZ"),
					gl.glGetUniformLocation(program, "uLightAmbient"),
					gl.glGetUniformLocation(program, "uLightIntensity"),
					-1,
						gl.glGetUniformLocation(program, "uBrightness"),
						gl.glGetUniformLocation(program, "uContrast"),
						gl.glGetUniformLocation(program, "uGamma"),
						gl.glGetUniformLocation(program, "uSaturation"),
						-1,
					gl.glGetUniformLocation(program, "uToneRed"),
					gl.glGetUniformLocation(program, "uToneGreen"),
					gl.glGetUniformLocation(program, "uToneBlue"),
					gl.glGetUniformLocation(program, "uToneBlend"),
					gl.glGetUniformLocation(program, "uTerrainReliefStrength"),
					gl.glGetUniformLocation(program, "uObjectReliefStrength"),
					gl.glGetUniformLocation(program, "uTerrainVariationEnabled"),
					gl.glGetUniformLocation(program, "uTerrainVariationStrength"),
					gl.glGetUniformLocation(program, "uTerrainVariationTolerance"),
					gl.glGetUniformLocation(program, "uTerrainVariationTargetRed"),
					gl.glGetUniformLocation(program, "uTerrainVariationTargetGreen"),
					gl.glGetUniformLocation(program, "uTerrainVariationTargetBlue"),
					gl.glGetUniformLocation(program, "uShadowMaskMinX"),
					gl.glGetUniformLocation(program, "uShadowMaskMinZ"),
					gl.glGetUniformLocation(program, "uShadowMaskInvSpanX"),
					gl.glGetUniformLocation(program, "uShadowMaskInvSpanZ"),
					gl.glGetUniformLocation(program, "uGlowMaskMinX"),
					gl.glGetUniformLocation(program, "uGlowMaskMinZ"),
					gl.glGetUniformLocation(program, "uGlowMaskInvSpanX"),
					gl.glGetUniformLocation(program, "uGlowMaskInvSpanZ"),
					gl.glGetUniformLocation(program, "uFogEnabled"),
					gl.glGetUniformLocation(program, "uFogStart"),
					gl.glGetUniformLocation(program, "uFogEnd"),
					gl.glGetUniformLocation(program, "uFogRed"),
					gl.glGetUniformLocation(program, "uFogGreen"),
					gl.glGetUniformLocation(program, "uFogBlue"));
			program = 0;
			return shaderProgram;
		} finally {
			if (program != 0) {
				gl.glDeleteProgram(program);
			}
			if (fragmentShader != 0) {
				gl.glDeleteShader(fragmentShader);
			}
			if (vertexShader != 0) {
				gl.glDeleteShader(vertexShader);
			}
		}
	}

	private static int compileShader(LwjglBindings gl, int type, String source) throws Exception {
		int shader = gl.glCreateShader(type);
		try {
			gl.glShaderSource(shader, source);
			gl.glCompileShader(shader);
			if (gl.glGetShaderi(shader, gl.GL_COMPILE_STATUS) == 0) {
				String log = gl.glGetShaderInfoLog(shader);
				throw new IllegalStateException("shader compile failed: " + log);
			}
			int compiledShader = shader;
			shader = 0;
			return compiledShader;
		} finally {
			if (shader != 0) {
				gl.glDeleteShader(shader);
			}
		}
	}

	void useWorld(FloatBuffer projectionMatrix, boolean textureEnabled) throws Exception {
		if (projectionMatrix == null) {
			throw new IllegalArgumentException("world shader requires an explicit projection matrix");
		}
		gl.glUseProgram(programId);
		if (bushTexelSizeUniform >= 0) {
			gl.glUniform1f(bushTexelSizeUniform, 1.0f / OpenGLWorldTextureCache.DEFAULT_ATLAS_SIZE);
		}
		gl.glUniform1i(geometryShadowEnabledUniform, 0);
		gl.glUniform1i(nearGeometrySamplerUniform, 3);
		gl.glUniform1i(farGeometrySamplerUniform, 4);
        gl.glUniform1i(previousFarGeometrySamplerUniform, 6);
		if (projectionMatrixUniformLocation >= 0) {
			gl.glUniformMatrix4fv(projectionMatrixUniformLocation, false, projectionMatrix);
		}
		if (textureUniformLocation >= 0) {
			gl.glUniform1i(textureUniformLocation, 0);
		}
		if (shadowMaskUniformLocation >= 0) {
			gl.glUniform1i(shadowMaskUniformLocation, 1);
		}
		if (glowMaskUniformLocation >= 0) {
			gl.glUniform1i(glowMaskUniformLocation, 2);
		}
		if (textureEnabledUniformLocation >= 0) {
			gl.glUniform1i(textureEnabledUniformLocation, textureEnabled ? 1 : 0);
		}
		if (lightingModeUniformLocation >= 0) {
			gl.glUniform1i(lightingModeUniformLocation, RendererLightingSettings.getMode().ordinal());
		}
		if (brightnessUniformLocation >= 0) {
			gl.glUniform1f(
				brightnessUniformLocation,
				RendererDayNightCycle.currentBrightnessMultiplier()
					* RendererColorDiagnosticSettings.getDimnessMultiplier());
		}
		if (contrastUniformLocation >= 0) {
			gl.glUniform1f(contrastUniformLocation, RendererColorDiagnosticSettings.getContrastMultiplier());
		}
		if (gammaUniformLocation >= 0) {
			gl.glUniform1f(gammaUniformLocation, RendererColorDiagnosticSettings.getGammaValue());
		}
		if (saturationUniformLocation >= 0) {
			gl.glUniform1f(saturationUniformLocation, RendererColorDiagnosticSettings.getSaturationMultiplier());
		}
		if (fogStrengthUniformLocation >= 0) {
			gl.glUniform1f(fogStrengthUniformLocation, RendererFogSettings.getMode().multiplier);
		}
		RendererDayNightCycle.Presentation presentation = RendererDayNightCycle.currentPresentation();
		if (toneRedUniformLocation >= 0) {
			gl.glUniform1f(toneRedUniformLocation, presentation.redMultiplier);
		}
		if (toneGreenUniformLocation >= 0) {
			gl.glUniform1f(toneGreenUniformLocation, presentation.greenMultiplier);
		}
		if (toneBlueUniformLocation >= 0) {
			gl.glUniform1f(toneBlueUniformLocation, presentation.blueMultiplier);
		}
		if (toneBlendUniformLocation >= 0) {
			gl.glUniform1f(toneBlendUniformLocation, presentation.toneBlend);
		}
		if (terrainReliefStrengthUniformLocation >= 0) {
			gl.glUniform1f(
				terrainReliefStrengthUniformLocation,
				RendererReliefSettings.getTerrainStrength());
		}
		if (objectReliefStrengthUniformLocation >= 0) {
			gl.glUniform1f(
				objectReliefStrengthUniformLocation,
				RendererReliefSettings.getObjectStrength());
		}
		if (terrainVariationEnabledUniformLocation >= 0) {
			gl.glUniform1i(terrainVariationEnabledUniformLocation, RendererTerrainVariationSettings.isEnabled() ? 1 : 0);
		}
		if (terrainVariationStrengthUniformLocation >= 0) {
			gl.glUniform1f(terrainVariationStrengthUniformLocation, RendererTerrainVariationSettings.getStrength());
		}
		if (terrainVariationToleranceUniformLocation >= 0) {
			gl.glUniform1f(terrainVariationToleranceUniformLocation, RendererTerrainVariationSettings.getTolerance());
		}
		if (terrainVariationTargetRedUniformLocation >= 0) {
			gl.glUniform1f(terrainVariationTargetRedUniformLocation, RendererTerrainVariationSettings.getTargetRed());
		}
		if (terrainVariationTargetGreenUniformLocation >= 0) {
			gl.glUniform1f(terrainVariationTargetGreenUniformLocation, RendererTerrainVariationSettings.getTargetGreen());
		}
		if (terrainVariationTargetBlueUniformLocation >= 0) {
			gl.glUniform1f(terrainVariationTargetBlueUniformLocation, RendererTerrainVariationSettings.getTargetBlue());
		}
	}

	void useResidentChunk(
		FloatBuffer worldToClipMatrix,
		FloatBuffer worldViewMatrix,
		boolean textureEnabled,
		boolean rawMaterialMode,
		boolean remasterLightingEnabled,
		Renderer3DFrame frame,
		RemasterTerrainShadowMask shadowMask,
		RemasterGlowMask glowMask) throws Exception {
		if (worldViewMatrix == null) {
			throw new IllegalArgumentException("resident chunk shader requires an explicit world-view matrix");
		}
		useWorld(worldToClipMatrix, textureEnabled);
		if (worldViewMatrixUniformLocation >= 0) {
			gl.glUniformMatrix4fv(worldViewMatrixUniformLocation, false, worldViewMatrix);
		}
		if (rawMaterialModeUniformLocation >= 0) {
			gl.glUniform1i(rawMaterialModeUniformLocation, rawMaterialMode ? 1 : 0);
		}
		boolean shadowMaskEnabled = remasterLightingEnabled && shadowMask != null;
		if (shadowMaskEnabledUniformLocation >= 0) {
			gl.glUniform1i(shadowMaskEnabledUniformLocation, shadowMaskEnabled ? 1 : 0);
		}
		if (shadowMaskMinXUniformLocation >= 0) {
			gl.glUniform1f(shadowMaskMinXUniformLocation, shadowMaskEnabled ? shadowMask.minX : 0.0f);
		}
		if (shadowMaskMinZUniformLocation >= 0) {
			gl.glUniform1f(shadowMaskMinZUniformLocation, shadowMaskEnabled ? shadowMask.minZ : 0.0f);
		}
		if (shadowMaskInvSpanXUniformLocation >= 0) {
			gl.glUniform1f(shadowMaskInvSpanXUniformLocation, shadowMaskEnabled ? shadowMask.invSpanX : 0.0f);
		}
		if (shadowMaskInvSpanZUniformLocation >= 0) {
			gl.glUniform1f(shadowMaskInvSpanZUniformLocation, shadowMaskEnabled ? shadowMask.invSpanZ : 0.0f);
		}
		boolean glowMaskEnabled = remasterLightingEnabled && glowMask != null;
		if (glowMaskEnabledUniformLocation >= 0) {
			gl.glUniform1i(glowMaskEnabledUniformLocation, glowMaskEnabled ? 1 : 0);
		}
		if (glowMaskMinXUniformLocation >= 0) {
			gl.glUniform1f(glowMaskMinXUniformLocation, glowMaskEnabled ? glowMask.minX : 0.0f);
		}
		if (glowMaskMinZUniformLocation >= 0) {
			gl.glUniform1f(glowMaskMinZUniformLocation, glowMaskEnabled ? glowMask.minZ : 0.0f);
		}
		if (glowMaskInvSpanXUniformLocation >= 0) {
			gl.glUniform1f(glowMaskInvSpanXUniformLocation, glowMaskEnabled ? glowMask.invSpanX : 0.0f);
		}
		if (glowMaskInvSpanZUniformLocation >= 0) {
			gl.glUniform1f(glowMaskInvSpanZUniformLocation, glowMaskEnabled ? glowMask.invSpanZ : 0.0f);
		}
		if (remasterLightingEnabledUniformLocation >= 0) {
			gl.glUniform1i(remasterLightingEnabledUniformLocation, remasterLightingEnabled ? 1 : 0);
		}
		if (lightDirectionXUniformLocation >= 0) {
			gl.glUniform1f(lightDirectionXUniformLocation, RendererRemasterLightSettings.getLightDirectionX());
		}
		if (lightDirectionYUniformLocation >= 0) {
			gl.glUniform1f(lightDirectionYUniformLocation, RendererRemasterLightSettings.getLightDirectionY());
		}
		if (lightDirectionZUniformLocation >= 0) {
			gl.glUniform1f(lightDirectionZUniformLocation, RendererRemasterLightSettings.getLightDirectionZ());
		}
		if (lightAmbientUniformLocation >= 0) {
			gl.glUniform1f(lightAmbientUniformLocation, RendererRemasterLightSettings.getAmbient());
		}
		if (lightIntensityUniformLocation >= 0) {
			gl.glUniform1f(lightIntensityUniformLocation, RendererRemasterLightSettings.getIntensity());
		}
		boolean fogEnabled =
			!rawMaterialMode
				&& frame != null
				&& RendererFogSettings.getMode() != RendererFogSettings.Mode.OFF;
		if (fogEnabledUniformLocation >= 0) {
			gl.glUniform1i(fogEnabledUniformLocation, fogEnabled ? 1 : 0);
		}
		if (fogStartUniformLocation >= 0) {
			gl.glUniform1f(fogStartUniformLocation, fogEnabled ? frame.getFogStartDistance() : 0.0f);
		}
		if (fogEndUniformLocation >= 0) {
			gl.glUniform1f(fogEndUniformLocation, fogEnabled ? frame.getFogDistance() : 1.0f);
		}
		RendererDayNightCycle.Presentation presentation = RendererDayNightCycle.currentPresentation();
		if (fogRedUniformLocation >= 0) {
			gl.glUniform1f(fogRedUniformLocation, presentation.fogRed);
		}
		if (fogGreenUniformLocation >= 0) {
			gl.glUniform1f(fogGreenUniformLocation, presentation.fogGreen);
		}
		if (fogBlueUniformLocation >= 0) {
			gl.glUniform1f(fogBlueUniformLocation, presentation.fogBlue);
		}
	}

	void setGeometryShadowWorldOffsets(float x, float z) throws Exception {
		gl.glUniform1f(geometryShadowWorldOffsetXUniform, x);
		gl.glUniform1f(geometryShadowWorldOffsetZUniform, z);
	}

	void bindGeometryShadows(OpenGLGeometryShadows shadows) throws Exception {
		if (shadows != null) shadows.bindReceiver(programId);
	}

	void setTextureEnabled(boolean textureEnabled) throws Exception {
		if (textureEnabledUniformLocation >= 0) {
			gl.glUniform1i(textureEnabledUniformLocation, textureEnabled ? 1 : 0);
		}
	}

	void setTerrainTextureBounds(OpenGLTextureRegion region, OpenGLTextureRegion snow, OpenGLTextureRegion swamp) throws Exception {
		if (swampBoundsUniform >= 0) {
			if (swamp != null && region.getTextureId() == swamp.getTextureId()) {
				gl.glUniform4f(swampBoundsUniform, swamp.getU0(), swamp.getV0(), swamp.getU1(), swamp.getV1());
			} else {
				gl.glUniform4f(swampBoundsUniform, 0, 0, 0, 0);
			}
		}
		// Both materials share the desktop world atlas on sampler zero.
		if (snowBoundsUniform >= 0) {
			if (snow != null && region.getTextureId() == snow.getTextureId()) {
				gl.glUniform4f(snowBoundsUniform, snow.getU0(), snow.getV0(), snow.getU1(), snow.getV1());
			} else {
				gl.glUniform4f(snowBoundsUniform, 0, 0, 0, 0);
			}
		}
		if (terrainTextureBoundsUniform >= 0) {
			gl.glUniform4f(terrainTextureBoundsUniform, region.getU0(), region.getV0(), region.getU1(), region.getV1());
		}
	}

	void setChunkOffsets(
		float offsetX,
		float offsetZ,
		float terrainWorldOffsetX,
		float terrainWorldOffsetZ) throws Exception {
		if (chunkOffsetXUniformLocation >= 0) {
			gl.glUniform1f(chunkOffsetXUniformLocation, offsetX);
		}
		if (chunkOffsetZUniformLocation >= 0) {
			gl.glUniform1f(chunkOffsetZUniformLocation, offsetZ);
		}
		if (terrainWorldOffsetXUniformLocation >= 0) {
			gl.glUniform1f(
				terrainWorldOffsetXUniformLocation,
				terrainWorldOffsetX);
		}
		if (terrainWorldOffsetZUniformLocation >= 0) {
			gl.glUniform1f(
				terrainWorldOffsetZUniformLocation,
				terrainWorldOffsetZ);
		}
	}

    private int[] terrainDefinitionUniforms;
    void setTerrainDefinition(int mode, TerrainDefinitionField field) throws Exception {
        if(terrainDefinitionUniforms==null) {
            String[] names={"uTerrainDefinitionMode","uTerrainDefinitionFieldEnabled","uTerrainDefinitionField","uTerrainDefinitionMinX","uTerrainDefinitionMinZ","uTerrainDefinitionInvWidth","uTerrainDefinitionInvHeight"};
            terrainDefinitionUniforms=new int[names.length];
            for(int i=0;i<names.length;i++)terrainDefinitionUniforms[i]=gl.glGetUniformLocation(programId,names[i]);
        }
        gl.glUniform1i(terrainDefinitionUniforms[0],mode);
        gl.glUniform1i(terrainDefinitionUniforms[1],field==null?0:1);
        gl.glUniform1i(terrainDefinitionUniforms[2],7);
        if(field!=null) {
            gl.glUniform1f(terrainDefinitionUniforms[3],field.minX);gl.glUniform1f(terrainDefinitionUniforms[4],field.minZ);
            gl.glUniform1f(terrainDefinitionUniforms[5],1.0f/field.width);gl.glUniform1f(terrainDefinitionUniforms[6],1.0f/field.height);
        }
    }

	void bindWorldParityAttributes(
		int positionComponents,
		int textureCoordComponents,
		int materialColorComponents,
		int rawMaterialColorComponents,
		int baseLegacyLightComponents,
		int normalComponents,
		int modelKindComponents,
		int materialFamilyComponents,
		int terrainVariationMaskComponents,
		int terrainBlendColorComponents,
		int terrainBlendStrengthComponents,
		int strideBytes,
		long positionOffsetBytes,
		long textureCoordOffsetBytes,
		long materialColorOffsetBytes,
		long rawMaterialColorOffsetBytes,
		long baseLegacyLightOffsetBytes,
		long normalOffsetBytes,
		long modelKindOffsetBytes,
		long materialFamilyOffsetBytes,
		long terrainVariationMaskOffsetBytes,
		long terrainBlendColorOffsetBytes,
		long terrainBlendStrengthOffsetBytes) throws Exception {
		gl.glDisableClientState(gl.GL_COLOR_ARRAY);
		gl.glDisableClientState(gl.GL_TEXTURE_COORD_ARRAY);
		gl.glEnableVertexAttribArray(POSITION_ATTRIBUTE_LOCATION);
		gl.glEnableVertexAttribArray(TEXTURE_COORD_ATTRIBUTE_LOCATION);
		gl.glEnableVertexAttribArray(MATERIAL_COLOR_ATTRIBUTE_LOCATION);
		gl.glEnableVertexAttribArray(RAW_MATERIAL_COLOR_ATTRIBUTE_LOCATION);
		gl.glEnableVertexAttribArray(BASE_LEGACY_LIGHT_ATTRIBUTE_LOCATION);
		gl.glEnableVertexAttribArray(NORMAL_ATTRIBUTE_LOCATION);
		gl.glEnableVertexAttribArray(MODEL_KIND_ATTRIBUTE_LOCATION);
		gl.glEnableVertexAttribArray(MATERIAL_FAMILY_ATTRIBUTE_LOCATION);
		gl.glEnableVertexAttribArray(TERRAIN_VARIATION_MASK_ATTRIBUTE_LOCATION);
		gl.glEnableVertexAttribArray(TERRAIN_BLEND_COLOR_ATTRIBUTE_LOCATION);
		gl.glEnableVertexAttribArray(TERRAIN_BLEND_STRENGTH_ATTRIBUTE_LOCATION);
		gl.glVertexAttribPointer(
			POSITION_ATTRIBUTE_LOCATION,
			positionComponents,
			gl.GL_FLOAT,
			false,
			strideBytes,
			positionOffsetBytes);
		gl.glVertexAttribPointer(
			TEXTURE_COORD_ATTRIBUTE_LOCATION,
			textureCoordComponents,
			gl.GL_FLOAT,
			false,
			strideBytes,
			textureCoordOffsetBytes);
		gl.glVertexAttribPointer(
			MATERIAL_COLOR_ATTRIBUTE_LOCATION,
			materialColorComponents,
			gl.GL_FLOAT,
			false,
			strideBytes,
			materialColorOffsetBytes);
		gl.glVertexAttribPointer(
			RAW_MATERIAL_COLOR_ATTRIBUTE_LOCATION,
			rawMaterialColorComponents,
			gl.GL_FLOAT,
			false,
			strideBytes,
			rawMaterialColorOffsetBytes);
		gl.glVertexAttribPointer(
			BASE_LEGACY_LIGHT_ATTRIBUTE_LOCATION,
			baseLegacyLightComponents,
			gl.GL_FLOAT,
			false,
			strideBytes,
			baseLegacyLightOffsetBytes);
		gl.glVertexAttribPointer(
			NORMAL_ATTRIBUTE_LOCATION,
			normalComponents,
			gl.GL_FLOAT,
			false,
			strideBytes,
			normalOffsetBytes);
		gl.glVertexAttribPointer(
			MODEL_KIND_ATTRIBUTE_LOCATION,
			modelKindComponents,
			gl.GL_FLOAT,
			false,
			strideBytes,
			modelKindOffsetBytes);
		gl.glVertexAttribPointer(
			MATERIAL_FAMILY_ATTRIBUTE_LOCATION,
			materialFamilyComponents,
			gl.GL_FLOAT,
			false,
			strideBytes,
			materialFamilyOffsetBytes);
		gl.glVertexAttribPointer(
			TERRAIN_VARIATION_MASK_ATTRIBUTE_LOCATION,
			terrainVariationMaskComponents,
			gl.GL_FLOAT,
			false,
			strideBytes,
			terrainVariationMaskOffsetBytes);
		gl.glVertexAttribPointer(
			TERRAIN_BLEND_COLOR_ATTRIBUTE_LOCATION,
			terrainBlendColorComponents,
			gl.GL_FLOAT,
			false,
			strideBytes,
			terrainBlendColorOffsetBytes);
		gl.glVertexAttribPointer(
			TERRAIN_BLEND_STRENGTH_ATTRIBUTE_LOCATION,
			terrainBlendStrengthComponents,
			gl.GL_FLOAT,
			false,
			strideBytes,
			terrainBlendStrengthOffsetBytes);
	}

	void bindWorldTextureAttributes(
		int positionComponents,
		int textureCoordComponents,
		int materialColorComponents,
		int legacyLightComponents,
		int baseLegacyLightComponents,
		int rawMaterialColorComponents,
		int strideBytes,
		long positionOffsetBytes,
		long textureCoordOffsetBytes,
		long materialColorOffsetBytes,
		long legacyLightOffsetBytes,
		long baseLegacyLightOffsetBytes,
		long rawMaterialColorOffsetBytes) throws Exception {
		gl.glDisableClientState(gl.GL_COLOR_ARRAY);
		gl.glDisableClientState(gl.GL_TEXTURE_COORD_ARRAY);
		gl.glEnableVertexAttribArray(POSITION_ATTRIBUTE_LOCATION);
		gl.glEnableVertexAttribArray(TEXTURE_COORD_ATTRIBUTE_LOCATION);
		gl.glEnableVertexAttribArray(MATERIAL_COLOR_ATTRIBUTE_LOCATION);
		gl.glEnableVertexAttribArray(LEGACY_LIGHT_ATTRIBUTE_LOCATION);
		gl.glEnableVertexAttribArray(BASE_LEGACY_LIGHT_ATTRIBUTE_LOCATION);
		gl.glEnableVertexAttribArray(RAW_MATERIAL_COLOR_ATTRIBUTE_LOCATION);
		gl.glVertexAttribPointer(
			POSITION_ATTRIBUTE_LOCATION,
			positionComponents,
			gl.GL_FLOAT,
			false,
			strideBytes,
			positionOffsetBytes);
		gl.glVertexAttribPointer(
			TEXTURE_COORD_ATTRIBUTE_LOCATION,
			textureCoordComponents,
			gl.GL_FLOAT,
			false,
			strideBytes,
			textureCoordOffsetBytes);
		gl.glVertexAttribPointer(
			MATERIAL_COLOR_ATTRIBUTE_LOCATION,
			materialColorComponents,
			gl.GL_FLOAT,
			false,
			strideBytes,
			materialColorOffsetBytes);
		gl.glVertexAttribPointer(
			LEGACY_LIGHT_ATTRIBUTE_LOCATION,
			legacyLightComponents,
			gl.GL_FLOAT,
			false,
			strideBytes,
			legacyLightOffsetBytes);
		gl.glVertexAttribPointer(
			BASE_LEGACY_LIGHT_ATTRIBUTE_LOCATION,
			baseLegacyLightComponents,
			gl.GL_FLOAT,
			false,
			strideBytes,
			baseLegacyLightOffsetBytes);
		gl.glVertexAttribPointer(
			RAW_MATERIAL_COLOR_ATTRIBUTE_LOCATION,
			rawMaterialColorComponents,
			gl.GL_FLOAT,
			false,
			strideBytes,
			rawMaterialColorOffsetBytes);
	}

	void bindWorldFlatColorAttributes(
		int positionComponents,
		int textureCoordComponents,
		int materialColorComponents,
		int strideBytes,
		long positionOffsetBytes,
		long textureCoordOffsetBytes,
		long materialColorOffsetBytes,
		long legacyLightOffsetBytes,
		long baseLegacyLightOffsetBytes,
		long rawMaterialColorOffsetBytes) throws Exception {
		bindWorldTextureAttributes(
			positionComponents,
			textureCoordComponents,
			materialColorComponents,
			1,
			1,
			3,
			strideBytes,
			positionOffsetBytes,
			textureCoordOffsetBytes,
			materialColorOffsetBytes,
			legacyLightOffsetBytes,
			baseLegacyLightOffsetBytes,
			rawMaterialColorOffsetBytes);
	}

	void unbindWorldTextureAttributes() throws Exception {
		gl.glDisableVertexAttribArray(MATERIAL_FAMILY_ATTRIBUTE_LOCATION);
		gl.glDisableVertexAttribArray(TERRAIN_BLEND_STRENGTH_ATTRIBUTE_LOCATION);
		gl.glDisableVertexAttribArray(TERRAIN_BLEND_COLOR_ATTRIBUTE_LOCATION);
		gl.glDisableVertexAttribArray(TERRAIN_VARIATION_MASK_ATTRIBUTE_LOCATION);
		gl.glDisableVertexAttribArray(MODEL_KIND_ATTRIBUTE_LOCATION);
		gl.glDisableVertexAttribArray(NORMAL_ATTRIBUTE_LOCATION);
		gl.glDisableVertexAttribArray(RAW_MATERIAL_COLOR_ATTRIBUTE_LOCATION);
		gl.glDisableVertexAttribArray(BASE_LEGACY_LIGHT_ATTRIBUTE_LOCATION);
		gl.glDisableVertexAttribArray(LEGACY_LIGHT_ATTRIBUTE_LOCATION);
		gl.glDisableVertexAttribArray(MATERIAL_COLOR_ATTRIBUTE_LOCATION);
		gl.glDisableVertexAttribArray(TEXTURE_COORD_ATTRIBUTE_LOCATION);
		gl.glDisableVertexAttribArray(POSITION_ATTRIBUTE_LOCATION);
	}

	@Override
	public void close() throws Exception {
		if (closed) {
			return;
		}
		closed = true;
		if (programId != 0) {
			gl.glDeleteProgram(programId);
		}
	}
}
