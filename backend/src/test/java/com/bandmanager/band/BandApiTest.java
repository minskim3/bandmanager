package com.bandmanager.band;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.bandmanager.TestcontainersConfiguration;
import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

@Import(TestcontainersConfiguration.class)
@SpringBootTest
@AutoConfigureMockMvc
class BandApiTest {

	@Autowired
	MockMvc mvc;

	@Test
	@Tag("FR-1")
	@Tag("NFR-1")
	void 밴드를_만들면_base62_10자_초대_코드가_발급된다() throws Exception {
		mvc.perform(post("/api/bands").contentType(MediaType.APPLICATION_JSON).content("""
				{"name": "  주말밴드  "}
				"""))
			.andExpect(status().isCreated())
			.andExpect(jsonPath("$.code").value(org.hamcrest.Matchers.matchesPattern("[0-9A-Za-z]{10}")))
			.andExpect(jsonPath("$.name").value("주말밴드"));
	}

	@Test
	@Tag("FR-1")
	void 밴드_이름이_비었거나_20자를_넘으면_400() throws Exception {
		// \u3000: 한글 입력기로 치기 쉬운 전각 공백. 이것만으로 된 이름도 빈 이름으로 거부해야 한다
		for (String name : new String[] { "", "   ", "\u3000\u3000", "가".repeat(21) }) {
			mvc.perform(post("/api/bands").contentType(MediaType.APPLICATION_JSON)
				.content("{\"name\": \"" + name + "\"}")).andExpect(status().isBadRequest());
		}
		mvc.perform(post("/api/bands").contentType(MediaType.APPLICATION_JSON)
			.content("{\"name\": \"" + "가".repeat(20) + "\"}")).andExpect(status().isCreated());
	}

	@Test
	@Tag("FR-2")
	void 초대_코드로_밴드를_조회한다() throws Exception {
		String body = mvc.perform(post("/api/bands").contentType(MediaType.APPLICATION_JSON).content("""
				{"name": "주말밴드"}
				""")).andReturn().getResponse().getContentAsString();
		String code = JsonPath.read(body, "$.code");

		mvc.perform(get("/api/bands/{code}", code))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.code").value(code))
			.andExpect(jsonPath("$.name").value("주말밴드"));
	}

	@Test
	void 없는_초대_코드는_404() throws Exception {
		mvc.perform(get("/api/bands/{code}", "nope000000"))
			.andExpect(status().isNotFound())
			.andExpect(jsonPath("$.detail").value("밴드를 찾을 수 없어요"));
	}

}
