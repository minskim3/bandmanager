package com.bandmanager.recording;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/** FR-13: 곡의 합주 기록을 합주 날짜로 묶고 테이크 번호를 붙인다. */
final class RecordingTimeline {

	private static final Comparator<Recording> UPLOAD_ORDER = Comparator.comparing(Recording::getCreatedAt)
		.thenComparing(Recording::getId, Comparator.nullsLast(Comparator.naturalOrder()));

	private RecordingTimeline() {
	}

	/**
	 * FR-13.1 최근 날짜부터. FR-13.2 같은 날 녹음이 2개 이상이면 올린 순서대로 테이크 1, 2…, 1개면 번호 없음.
	 * FR-13.3 영상 링크는 번호 없이 녹음 뒤에. FR-13.4 남은 녹음으로만 세므로 삭제하면 다시 매겨진다.
	 */
	static List<DateGroup> of(List<Recording> recordings) {
		Map<LocalDate, List<Recording>> byDate = new TreeMap<>(Comparator.reverseOrder());
		for (Recording recording : recordings) {
			byDate.computeIfAbsent(recording.getRehearsalDate(), date -> new ArrayList<>()).add(recording);
		}
		List<DateGroup> groups = new ArrayList<>();
		byDate.forEach((date, sameDay) -> {
			List<Recording> audios = sameDay.stream()
				.filter(r -> r.getType() == RecordingType.AUDIO)
				.sorted(UPLOAD_ORDER)
				.toList();
			List<Entry> entries = new ArrayList<>();
			for (int i = 0; i < audios.size(); i++) {
				entries.add(new Entry(audios.get(i), audios.size() >= 2 ? i + 1 : null));
			}
			sameDay.stream()
				.filter(r -> r.getType() == RecordingType.VIDEO_LINK)
				.sorted(UPLOAD_ORDER)
				.forEach(video -> entries.add(new Entry(video, null)));
			groups.add(new DateGroup(date, entries));
		});
		return groups;
	}

	record DateGroup(LocalDate rehearsalDate, List<Entry> entries) {
	}

	record Entry(Recording recording, Integer take) {
	}

}
