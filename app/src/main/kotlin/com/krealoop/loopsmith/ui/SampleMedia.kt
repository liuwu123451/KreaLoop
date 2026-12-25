package com.krealoop.loopsmith.ui

/** The sample media used for demonstration are all publicly accessible addresses; they can be deleted after accessing the real content. */
data class SampleVideo(val title: String, val url: String)

data class SampleImage(val title: String, val url: String)

object SampleMedia {
    val videos: List<SampleVideo> = listOf(
        SampleVideo(
            title = "Big Buck Bunny",
            url = "https://storage.googleapis.com/exoplayer-test-media-0/BigBuckBunny_320x180.mp4",
        ),
        SampleVideo(
            title = "For Bigger Blazes",
            url = "https://media.w3.org/2010/05/sintel/trailer.mp4",
        ),
        SampleVideo(
            title = "Sintel",
            url = "https://www.w3schools.com/html/mov_bbb.mp4",
        ),
        SampleVideo(
            title = "Elephants Dream",
            url = "https://media.w3.org/2010/05/bunny/trailer.mp4",
        ),
    )

    val images: List<SampleImage> = listOf(
        SampleImage("Mountain", "https://picsum.photos/id/1018/800/1000"),
        SampleImage("Ocean", "https://picsum.photos/id/1002/800/1000"),
        SampleImage("City", "https://picsum.photos/id/1075/800/1000"),
        SampleImage("Forest", "https://picsum.photos/id/1039/800/1000"),
        SampleImage("Room", "https://picsum.photos/id/1084/800/1000"),
        SampleImage("Portrait", "https://picsum.photos/id/1005/800/1000"),
    )
}