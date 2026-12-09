package org.quietinterval

import androidx.compose.foundation.Image
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.painterResource
import org.quietinterval.resources.Res
import org.quietinterval.resources.brandi_carlile
import org.quietinterval.resources.david_bowie
import org.quietinterval.resources.elton_1975
import org.quietinterval.resources.elton_1986
import org.quietinterval.resources.freddie_mercury
import org.quietinterval.resources.george_michael
import org.quietinterval.resources.pride_adam_lambert
import org.quietinterval.resources.pride_anderson_cooper
import org.quietinterval.resources.pride_billy_porter
import org.quietinterval.resources.pride_boy_george
import org.quietinterval.resources.pride_ellen_degeneres
import org.quietinterval.resources.pride_ian_mckellen
import org.quietinterval.resources.pride_jane_lynch
import org.quietinterval.resources.pride_kd_lang
import org.quietinterval.resources.pride_lil_nas_x
import org.quietinterval.resources.pride_lily_tomlin
import org.quietinterval.resources.pride_matt_bomer
import org.quietinterval.resources.pride_melissa_etheridge
import org.quietinterval.resources.pride_neil_patrick_harris
import org.quietinterval.resources.pride_ricky_martin
import org.quietinterval.resources.pride_rufus_wainwright
import org.quietinterval.resources.pride_stephen_fry
import org.quietinterval.resources.pride_troye_sivan
import org.quietinterval.resources.pride_wanda_sykes

private data class PridePortrait(val photo: DrawableResource, val label: String)

private val prideLineup = listOf(
    PridePortrait(Res.drawable.freddie_mercury, "Freddie Mercury performing in 1977"),
    PridePortrait(Res.drawable.david_bowie, "David Bowie performing as Ziggy Stardust"),
    PridePortrait(Res.drawable.george_michael, "George Michael performing on the 25 Live tour"),
    PridePortrait(Res.drawable.brandi_carlile, "Brandi Carlile performing at Chase Center"),
)

private val pridePortraits = listOf(
    PridePortrait(Res.drawable.pride_billy_porter, "Billy Porter"),
    PridePortrait(Res.drawable.pride_lily_tomlin, "Lily Tomlin"),
    PridePortrait(Res.drawable.pride_troye_sivan, "Troye Sivan"),
    PridePortrait(Res.drawable.pride_ian_mckellen, "Ian McKellen"),
    PridePortrait(Res.drawable.pride_ricky_martin, "Ricky Martin"),
    PridePortrait(Res.drawable.pride_melissa_etheridge, "Melissa Etheridge"),
    PridePortrait(Res.drawable.pride_wanda_sykes, "Wanda Sykes"),
    PridePortrait(Res.drawable.pride_stephen_fry, "Stephen Fry"),
    PridePortrait(Res.drawable.pride_lil_nas_x, "Lil Nas X"),
    PridePortrait(Res.drawable.pride_kd_lang, "k.d. lang"),
    PridePortrait(Res.drawable.pride_boy_george, "Boy George"),
    PridePortrait(Res.drawable.pride_jane_lynch, "Jane Lynch"),
    PridePortrait(Res.drawable.pride_adam_lambert, "Adam Lambert"),
    PridePortrait(Res.drawable.pride_anderson_cooper, "Anderson Cooper"),
    PridePortrait(Res.drawable.pride_ellen_degeneres, "Ellen DeGeneres"),
    PridePortrait(Res.drawable.pride_neil_patrick_harris, "Neil Patrick Harris"),
    PridePortrait(Res.drawable.pride_rufus_wainwright, "Rufus Wainwright"),
    PridePortrait(Res.drawable.pride_matt_bomer, "Matt Bomer"),
)

private val railPhotos = prideLineup + pridePortraits.take(8)
private val narrowPhotos = prideLineup + pridePortraits.take(2)
private val overviewPhotos = pridePortraits.subList(7, 12)
private val timerPhotos = pridePortraits.takeLast(8)

@Composable
internal fun PridePhotoWallpaper(modifier: Modifier) {
    BoxWithConstraints(modifier.clipToBounds()) {
        val columns = (maxWidth / 110.dp).toInt().coerceIn(4, 24)
        val rowHeight = (maxWidth / columns).coerceIn(70.dp, 148.dp)
        val rows = (maxHeight / rowHeight).toInt().coerceIn(0, 30) + 1
        Column {
            repeat(rows) { row ->
                Row(Modifier.fillMaxWidth().height(rowHeight), verticalAlignment = Alignment.CenterVertically) {
                    repeat(columns) { column ->
                        val index = row * columns + column
                        val portrait = pridePortraits[index % pridePortraits.size]
                        PridePhoto(
                            portrait, if ((row + column) % 2 == 0) -12f else 9f,
                            Modifier.weight(1f).padding(horizontal = 9.dp).height(rowHeight * .77f).alpha(.87f),
                            frameColor = PrideRainbow[index % (PrideRainbow.size - 1)],
                            decorative = true,
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun PrideEltonPhoto(modifier: Modifier) = PridePhoto(
    PridePortrait(Res.drawable.elton_1986, "Elton John at the 1986 Prince’s Trust Rock Gala"), 7f, modifier,
)

@Composable
internal fun PrideLineup(modifier: Modifier, rail: Boolean) {
    Column(modifier.padding(5.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        if (rail) {
            for (row in railPhotos.chunked(3)) {
                PridePhotoRow(row)
            }
            PridePhoto(
                PridePortrait(Res.drawable.elton_1975, "Elton John performing in 1975"), -7f,
                Modifier.fillMaxWidth().aspectRatio(800f / 540f),
            )
        } else {
            PridePhotoRow(narrowPhotos)
        }
    }
}

@Composable
internal fun PrideOverviewPhotos() = PridePhotoRow(overviewPhotos, Modifier.padding(horizontal = 3.dp))

@Composable
internal fun PrideTimerPhotos() = PridePhotoRow(timerPhotos, Modifier.padding(horizontal = 5.dp))

@Composable
private fun PridePhotoRow(portraits: List<PridePortrait>, modifier: Modifier = Modifier) {
    Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
        portraits.forEachIndexed { index, portrait ->
            PridePhoto(
                portrait, if (index % 2 == 0) -6f else 6f,
                Modifier.weight(1f).aspectRatio(1.08f),
            )
        }
    }
}

@Composable
private fun PridePhoto(
    portrait: PridePortrait, tilt: Float, modifier: Modifier,
    frameColor: Color = Color.White, decorative: Boolean = false,
) {
    val frame = RoundedCornerShape(5.dp)
    Image(
        painterResource(portrait.photo), contentDescription = portrait.label.takeUnless { decorative },
        modifier = modifier.rotate(tilt).clip(frame).border(3.dp, frameColor, frame),
        contentScale = ContentScale.Crop,
    )
}
