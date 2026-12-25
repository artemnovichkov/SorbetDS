// Smooth font: shared by the composer and the pass which looks for letters.
// See GPU2D_SmoothFont.
const uint kFontParameters = 2u * (2u * 192u * 32u) + 16u;
const uint kB1FontShift = 25u;
const uint kB1FontLevel = 3u << kB1FontShift;
const uint kB1Font = 15u << kB1FontShift;
const uint kFontPen = 0u;
const uint kFontOutlined = 2u;
const uint kFontOnModel = 3u;
const uint kFontHasModel = 8u;

// A cell for every native pixel: letter pixel, style and flags, pixel behind the
// letter, pixel of the edge, then 8 bits for each output pixel: half of the
// distance from the pen or the coverage of a bold letter.
const uint kFontCells = 2u * 192u * 256u * 2u;
const uint kFontCellHeader = 3u;
const uint kFontMaxScale = 8u;
const uint kFontCellFound = 1u << 30u;
const uint kFontCellNear = 1u << 31u;

uint fontCellIndex(uint screen, uint x, uint y, uint outputScale)
{
    uint size = kFontCellHeader + (outputScale * outputScale + 3u) / 4u;
    return kFontCells + ((screen * 192u + y) * 256u + x) * size;
}

// First word of a native pixel in the output of the composer.
uint fontIndex(uint engine, ivec2 p)
{
    return ((engine * 192u + uint(p.y)) * 256u + uint(p.x)) * 2u;
}
