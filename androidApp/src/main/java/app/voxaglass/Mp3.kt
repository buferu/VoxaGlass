package app.voxaglass

import de.sciss.jump3r.mp3.BitStream
import de.sciss.jump3r.mp3.GainAnalysis
import de.sciss.jump3r.mp3.ID3Tag
import de.sciss.jump3r.mp3.Lame
import de.sciss.jump3r.mp3.MPEGMode
import de.sciss.jump3r.mp3.Presets
import de.sciss.jump3r.mp3.Quantize
import de.sciss.jump3r.mp3.QuantizePVT
import de.sciss.jump3r.mp3.Reservoir
import de.sciss.jump3r.mp3.Takehiro
import de.sciss.jump3r.mp3.VBRTag
import de.sciss.jump3r.mp3.Version
import de.sciss.jump3r.mpg.Common
import de.sciss.jump3r.mpg.Interface
import de.sciss.jump3r.mpg.MPGLib
import java.io.InputStream
import java.io.OutputStream

// Use the LAME core directly. Its desktop wrapper requires javax.sound.sampled.
fun encodeMp3(pcm: InputStream, output: OutputStream) {
    val lame = Lame()
    val bitstream = BitStream()
    val analysis = GainAnalysis()
    val presets = Presets()
    val quant = Quantize()
    val tables = QuantizePVT()
    val reservoir = Reservoir()
    val takehiro = Takehiro()
    val tag = VBRTag()
    val version = Version()
    val id3 = ID3Tag()
    val decoder = MPGLib()
    val bridge = Interface()
    val common = Common()
    lame.setModules(analysis, bitstream, presets, tables, quant, tag, version, id3, decoder)
    bitstream.setModules(analysis, decoder, version, tag)
    presets.setModules(lame)
    id3.setModules(bitstream, version)
    quant.setModules(bitstream, reservoir, tables, takehiro)
    tables.setModules(takehiro, reservoir, lame.enc.psy)
    reservoir.setModules(bitstream)
    takehiro.setModules(tables)
    tag.setModules(lame, bitstream, version)
    decoder.setModules(bridge, common)
    bridge.setModules(tag, common)
    val flags = lame.lame_init()
    try {
        flags.num_channels = 1
        flags.in_samplerate = RATE
        flags.out_samplerate = RATE
        flags.mode = MPEGMode.MONO
        flags.brate = 128
        flags.quality = 3
        id3.id3tag_init(flags)
        flags.write_id3tag_automatic = false
        check(lame.lame_init_params(flags) == 0)
        val frame = IntArray(4096)
        val bytes = ByteArray(16384)
        while (true) {
            var n = 0
            while (n < frame.size) {
                val lo = pcm.read()
                val hi = pcm.read()
                if (lo < 0 || hi < 0) break
                frame[n++] = (lo or (hi shl 8)) shl 16
            }
            if (n == 0) break
            val count = lame.lame_encode_buffer_int(flags, frame, frame, n, bytes, 0, bytes.size)
            check(count >= 0)
            output.write(bytes, 0, count)
        }
        val tail = lame.lame_encode_flush(flags, bytes, 0, bytes.size)
        check(tail >= 0)
        output.write(bytes, 0, tail)
    } finally {
        lame.lame_close(flags)
    }
}
