package com.bandmanager.recording;

import com.bandmanager.auth.Account;
import com.bandmanager.auth.AccountService;
import com.bandmanager.comment.CommentService;
import com.bandmanager.member.Member;
import com.bandmanager.member.MemberService;
import com.bandmanager.song.Song;
import com.bandmanager.song.SongService;
import jakarta.servlet.http.HttpServletRequest;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Limit;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

@Service
class RecordingService {

	/** NFR-3: 합주 녹음 1시간 ≈ 60MB 기준 */
	static final long MAX_FILE_SIZE = 100L * 1024 * 1024;

	static final int RECENT_COUNT = 4;

	private static final Logger log = LoggerFactory.getLogger(RecordingService.class);

	private final RecordingRepository recordingRepository;

	private final RecordingStorage storage;

	private final MemberService memberService;

	private final AccountService accountService;

	private final SongService songService;

	private final CommentService commentService;

	RecordingService(RecordingRepository recordingRepository, RecordingStorage storage, MemberService memberService,
			AccountService accountService, SongService songService, CommentService commentService) {
		this.recordingRepository = recordingRepository;
		this.storage = storage;
		this.memberService = memberService;
		this.accountService = accountService;
		this.songService = songService;
		this.commentService = commentService;
	}

	/** FR-11: 검사 → S3 저장 → DB 저장. DB 저장이 실패하면 올린 파일을 지운다 (NFR-11). */
	Recording upload(String bandCode, String token, HttpServletRequest request, Long songId, MultipartFile file,
			LocalDate rehearsalDate, String place) {
		Uploader uploader = uploader(bandCode, token, request);
		Song song = songService.findSelectedSong(uploader.member(), songId);
		AudioFormat format = check(file);
		String key = "bands/%d/songs/%d/%s.%s".formatted(song.getBandId(), song.getId(), UUID.randomUUID(),
				format.extension());
		try (InputStream content = file.getInputStream()) {
			storage.put(key, content, file.getSize(), format.storedContentType());
		}
		catch (IOException e) {
			throw new UncheckedIOException(e);
		}
		try {
			return recordingRepository.saveAndFlush(Recording.audio(song.getId(), key, rehearsalDate, blankToNull(place),
					uploader.member().getId(), uploader.account().getId()));
		}
		catch (RuntimeException e) {
			deleteQuietly(key);
			throw e;
		}
	}

	/** FR-12: 링크만 저장한다 */
	Recording addVideoLink(String bandCode, String token, HttpServletRequest request, Long songId, String url,
			LocalDate rehearsalDate, String place) {
		Uploader uploader = uploader(bandCode, token, request);
		Song song = songService.findSelectedSong(uploader.member(), songId);
		return recordingRepository.saveAndFlush(Recording.videoLink(song.getId(), url.trim(), rehearsalDate,
				blankToNull(place), uploader.member().getId(), uploader.account().getId()));
	}

	/** FR-13 */
	Timeline timeline(String bandCode, String token, Long songId) {
		Member me = memberService.authenticate(bandCode, token);
		Song song = songService.findBandSong(me, songId);
		List<Recording> recordings = recordingRepository.findBySongId(song.getId());
		return new Timeline(RecordingTimeline.of(recordings),
				nicknames(recordings.stream().map(Recording::getMemberId).distinct().toList()), me);
	}

	/** FR-14: 밴드 홈에 보여줄 최근 녹음 4개와 각 녹음의 마지막 댓글 */
	Recent recent(String bandCode, String token) {
		Member me = memberService.authenticate(bandCode, token);
		List<RecordingRepository.Recent> recordings = recordingRepository.findRecent(me.getBandId(), Limit.of(RECENT_COUNT));
		return new Recent(recordings,
				nicknames(recordings.stream().map(RecordingRepository.Recent::getMemberId).distinct().toList()),
				commentService.lastComments(recordings.stream().map(RecordingRepository.Recent::getId).toList()));
	}

	/** FR-15 */
	String playUrl(String bandCode, String token, Long recordingId) {
		Member me = memberService.authenticate(bandCode, token);
		Recording recording = bandRecording(me, recordingId);
		if (recording.getType() != RecordingType.AUDIO) {
			throw recordingNotFound();
		}
		return storage.playUrl(recording.getFileKey());
	}

	/** FR-16: 올린 카카오 계정으로 로그인한 경우에만. 파일도 지운다. */
	void delete(String bandCode, String token, HttpServletRequest request, Long recordingId) {
		Member me = memberService.authenticate(bandCode, token);
		Account account = accountService.requireLogin(request);
		Recording recording = bandRecording(me, recordingId);
		if (!recording.uploadedBy(account.getId())) {
			throw new ResponseStatusException(HttpStatus.FORBIDDEN, "내가 올린 기록만 지울 수 있어요");
		}
		recordingRepository.delete(recording);
		if (recording.getType() == RecordingType.AUDIO) {
			deleteQuietly(recording.getFileKey());
		}
	}

	/**
	 * FR-21, NFR-2: 기록을 올리려면 로그인하고, 그 계정이 이 기기의 멤버와 연결되어 있어야 한다.
	 * 연결은 로그인에서 돌아올 때 프론트가 한다 (FR-22).
	 */
	private Uploader uploader(String bandCode, String token, HttpServletRequest request) {
		Member member = memberService.authenticate(bandCode, token);
		Account account = accountService.requireLogin(request);
		if (!account.getId().equals(member.getAccountId())) {
			throw new ResponseStatusException(HttpStatus.FORBIDDEN, "이 기기의 멤버와 카카오 계정을 먼저 연결해 주세요");
		}
		return new Uploader(member, account);
	}

	private static AudioFormat check(MultipartFile file) {
		if (file.isEmpty()) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "빈 파일은 올릴 수 없어요");
		}
		if (file.getSize() > MAX_FILE_SIZE) {
			throw new ResponseStatusException(HttpStatus.CONTENT_TOO_LARGE, "100MB 이하 파일만 올릴 수 있어요");
		}
		byte[] head;
		try (InputStream in = file.getInputStream()) {
			head = in.readNBytes(AudioFormat.HEAD_BYTES);
		}
		catch (IOException e) {
			throw new UncheckedIOException(e);
		}
		return AudioFormat.detect(file.getOriginalFilename(), file.getContentType(), head)
			.orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST, "m4a·mp3·aac 녹음 파일만 올릴 수 있어요"));
	}

	private Map<Long, String> nicknames(List<Long> memberIds) {
		return recordingRepository.findNicknames(memberIds)
			.stream()
			.collect(Collectors.toMap(RecordingRepository.Nickname::getId, RecordingRepository.Nickname::getNickname));
	}

	private Recording bandRecording(Member me, Long recordingId) {
		return recordingRepository.findInBand(recordingId, me.getBandId()).orElseThrow(RecordingService::recordingNotFound);
	}

	private void deleteQuietly(String key) {
		try {
			storage.delete(key);
		}
		catch (RuntimeException e) {
			log.warn("S3 파일을 지우지 못했어요. 고아 파일로 남음: {}", key, e);
		}
	}

	private static String blankToNull(String value) {
		return value == null || value.isBlank() ? null : value.trim();
	}

	private static ResponseStatusException recordingNotFound() {
		return new ResponseStatusException(HttpStatus.NOT_FOUND, "기록을 찾을 수 없어요");
	}

	private record Uploader(Member member, Account account) {
	}

	record Recent(List<RecordingRepository.Recent> recordings, Map<Long, String> nicknames,
			Map<Long, CommentService.LastComment> lastComments) {
	}

	record Timeline(List<RecordingTimeline.DateGroup> groups, Map<Long, String> nicknames, Member me) {
	}

}
