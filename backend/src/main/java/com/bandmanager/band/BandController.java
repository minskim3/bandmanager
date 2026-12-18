package com.bandmanager.band;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/bands")
class BandController {

	private final BandService bandService;

	BandController(BandService bandService) {
		this.bandService = bandService;
	}

	@PostMapping
	@ResponseStatus(HttpStatus.CREATED)
	BandResponse create(@Valid @RequestBody CreateBandRequest request) {
		return BandResponse.from(bandService.create(request.name()));
	}

	@GetMapping("/{code}")
	BandResponse get(@PathVariable String code) {
		return BandResponse.from(bandService.getByCode(code));
	}

	record CreateBandRequest(@NotBlank @Size(max = 20) String name) {
	}

	record BandResponse(String code, String name) {

		static BandResponse from(Band band) {
			return new BandResponse(band.getCode(), band.getName());
		}

	}

}
