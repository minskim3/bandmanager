package com.bandmanager.song;

/** YouTube에서 받아온 영상 정보. 화면에 보여줄 때만 쓰고 저장하지 않는다 (NFR-17). */
record YoutubeVideo(String videoId, String title, String channelTitle, String thumbnailUrl) {
}
