package com.example.rest.webserv.restfulwebservice.demo;

import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;

/**
 * Dynamic response filtering. The client picks fields with ?fields=field1,field2
 * (sparse fieldsets, like JSON:API and Google APIs). No Jackson filter wiring needed.
 */
@RestController
@Tag(name = "Demo: filtering")
public class FilteringController {

    public record SomeBean(String field1, String field2, String field3) {
        Map<String, Object> asMap() {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("field1", field1);
            m.put("field2", field2);
            m.put("field3", field3);
            return m;
        }
    }

    @GetMapping("/filtering")
    @Operation(summary = "One bean; default fields field1,field2")
    public Map<String, Object> one(@RequestParam(defaultValue = "field1,field2") String fields) {
        return select(new SomeBean("value1", "value2", "value3"), fields);
    }

    @GetMapping("/filtering-list")
    @Operation(summary = "A list; default fields field2,field3")
    public List<Map<String, Object>> list(@RequestParam(defaultValue = "field2,field3") String fields) {
        return List.of(new SomeBean("value1", "value2", "value3"), new SomeBean("value12", "value22", "value32"))
            .stream().map(b -> select(b, fields)).toList();
    }

    private static Map<String, Object> select(SomeBean bean, String fields) {
        Set<String> wanted = Arrays.stream(fields.split(",")).map(String::trim).collect(Collectors.toSet());
        Map<String, Object> out = new LinkedHashMap<>();
        bean.asMap().forEach((k, v) -> {
            if (wanted.contains(k)) {
                out.put(k, v);
            }
        });
        return out;
    }
}
