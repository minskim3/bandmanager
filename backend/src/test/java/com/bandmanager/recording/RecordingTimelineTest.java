package com.bandmanager.recording;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

@Tag("FR-13")
class RecordingTimelineTest {

	static final LocalDate DEC_11 = LocalDate.of(2026, 12, 11);

	static final LocalDate DEC_18 = LocalDate.of(2026, 12, 18);

	@Test
	void 최근_날짜부터_묶고_같은_날_녹음이_둘_이상이면_올린_순서로_테이크를_붙인다() {
		Recording second = audio(DEC_18, 20);
		Recording first = audio(DEC_18, 10);
		Recording video = video(DEC_18, 5);
		Recording only = audio(DEC_11, 30);

		List<RecordingTimeline.DateGroup> groups = RecordingTimeline.of(List.of(only, second, video, first));

		assertThat(groups).extracting(RecordingTimeline.DateGroup::rehearsalDate).containsExactly(DEC_18, DEC_11);
		assertThat(groups.get(0).entries()).extracting(RecordingTimeline.Entry::recording, RecordingTimeline.Entry::take)
			.containsExactly(tuple(first, 1), tuple(second, 2), tuple(video, null));
		assertThat(groups.get(1).entries()).extracting(RecordingTimeline.Entry::take).containsExactly((Integer) null);
	}

	@Test
	void 녹음이_지워지면_남은_녹음으로_다시_센다() {
		Recording third = audio(DEC_18, 30);
		Recording first = audio(DEC_18, 10);

		List<RecordingTimeline.DateGroup> groups = RecordingTimeline.of(List.of(third, first));

		assertThat(groups.get(0).entries()).extracting(RecordingTimeline.Entry::recording, RecordingTimeline.Entry::take)
			.containsExactly(tuple(first, 1), tuple(third, 2));
		assertThat(RecordingTimeline.of(List.of(third)).get(0).entries()).extracting(RecordingTimeline.Entry::take)
			.containsExactly((Integer) null);
	}

	private static Recording audio(LocalDate date, long second) {
		return new Recording(1L, RecordingType.AUDIO, "key-" + second, null, date, null, 1L, 1L,
				Instant.ofEpochSecond(second));
	}

	private static Recording video(LocalDate date, long second) {
		return new Recording(1L, RecordingType.VIDEO_LINK, null, "https://youtu.be/x", date, null, 1L, 1L,
				Instant.ofEpochSecond(second));
	}

}
