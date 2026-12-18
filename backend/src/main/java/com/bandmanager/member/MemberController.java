package com.bandmanager.member;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/bands/{code}/members")
class MemberController {

	static final String TOKEN_HEADER = "X-Member-Token";

	private final MemberService memberService;

	MemberController(MemberService memberService) {
		this.memberService = memberService;
	}

	@PostMapping
	@ResponseStatus(HttpStatus.CREATED)
	JoinResponse join(@PathVariable String code, @Valid @RequestBody JoinRequest request) {
		MemberService.Joined joined = memberService.join(code, request.nickname());
		return new JoinResponse(joined.member().getId(), joined.member().getNickname(), joined.token());
	}

	@GetMapping("/me")
	MemberResponse me(@PathVariable String code, @RequestHeader(name = TOKEN_HEADER, required = false) String token) {
		Member member = memberService.authenticate(code, token);
		return new MemberResponse(member.getId(), member.getNickname());
	}

	record JoinRequest(@NotBlank @Size(max = 12) String nickname) {
	}

	record JoinResponse(Long memberId, String nickname, String token) {
	}

	record MemberResponse(Long memberId, String nickname) {
	}

}
