package ai.braineous.rag.prompt.cgo.querygen.services;

import ai.braineous.rag.prompt.cgo.api.ValidationResult;
import ai.braineous.rag.prompt.observe.Console;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

public class QueryResultValidatorTest {

    @Test
    public void test_1() {
        QueryResultValidator validator =
                new QueryResultValidator();

        ValidationResult result =
                validator.validate("success");

        Console.log("queryresult.valid.success", String.valueOf(result));

        Assertions.assertNotNull(result);
        Assertions.assertTrue(result.isOk());
        Assertions.assertEquals("queryresult.contract.ok", result.getCode());
        Assertions.assertEquals("Query result contract is valid", result.getMessage());
        Assertions.assertEquals("llm_response_validation", result.getStage());
        Assertions.assertNull(result.getAnchorId());
        Assertions.assertNotNull(result.getMetadata());
        Assertions.assertEquals("success", result.getMetadata().get("result"));
    }

    @Test
    public void test_2() {
        QueryResultValidator validator =
                new QueryResultValidator();

        ValidationResult result =
                validator.validate("fail");

        Console.log("queryresult.valid.fail", String.valueOf(result));

        Assertions.assertTrue(result.isOk());
        Assertions.assertEquals("fail", result.getMetadata().get("result"));
    }

    @Test
    public void test_3() {
        QueryResultValidator validator =
                new QueryResultValidator();

        ValidationResult result =
                validator.validate(null);

        Console.log("queryresult.null", String.valueOf(result));

        Assertions.assertNotNull(result);
        Assertions.assertFalse(result.isOk());
        Assertions.assertEquals("queryresult.contract.empty", result.getCode());
        Assertions.assertEquals("LLM response is empty", result.getMessage());
        Assertions.assertEquals("llm_response_validation", result.getStage());
    }

    @Test
    public void test_4() {
        QueryResultValidator validator =
                new QueryResultValidator();

        ValidationResult result =
                validator.validate("");

        Console.log("queryresult.blank", String.valueOf(result));

        Assertions.assertFalse(result.isOk());
        Assertions.assertEquals("queryresult.contract.empty", result.getCode());
    }

    @Test
    public void test_5() {
        QueryResultValidator validator =
                new QueryResultValidator();

        ValidationResult result =
                validator.validate("{\"result\":\"success\"}");

        Console.log("queryresult.json.object", String.valueOf(result));

        Assertions.assertFalse(result.isOk());
        Assertions.assertEquals("queryresult.contract.noise", result.getCode());
        Assertions.assertEquals("Result must be exactly success or fail", result.getMessage());
    }

    @Test
    public void test_6() {
        QueryResultValidator validator =
                new QueryResultValidator();

        ValidationResult result =
                validator.validate("ELIGIBLE");

        Console.log("queryresult.noise", String.valueOf(result));

        Assertions.assertFalse(result.isOk());
        Assertions.assertEquals("queryresult.contract.noise", result.getCode());
    }

    @Test
    public void test_7() {
        QueryResultValidator validator =
                new QueryResultValidator();

        ValidationResult result =
                validator.validate(" success ");

        Console.log("queryresult.trim", String.valueOf(result));

        Assertions.assertTrue(result.isOk());
        Assertions.assertEquals("success", result.getMetadata().get("result"));
    }

    @Test
    public void test_8() {
        QueryResultValidator validator =
                new QueryResultValidator();

        ValidationResult result =
                validator.validate(" Success ");

        Console.log("queryresult.lowercase.trim.success", String.valueOf(result));

        Assertions.assertTrue(result.isOk());
        Assertions.assertEquals("queryresult.contract.ok", result.getCode());
        Assertions.assertEquals("success", result.getMetadata().get("result"));
    }

    @Test
    public void test_9() {
        QueryResultValidator validator =
                new QueryResultValidator();

        ValidationResult result =
                validator.validate("FAIL");

        Console.log("queryresult.lowercase.fail", String.valueOf(result));

        Assertions.assertTrue(result.isOk());
        Assertions.assertEquals("queryresult.contract.ok", result.getCode());
        Assertions.assertEquals("fail", result.getMetadata().get("result"));
    }

    @Test
    public void test_10() {
        QueryResultValidator validator =
                new QueryResultValidator();

        ValidationResult result =
                validator.validate("Success.");

        Console.log("queryresult.punctuation.success", String.valueOf(result));

        Assertions.assertTrue(result.isOk());
        Assertions.assertEquals("queryresult.contract.ok", result.getCode());
        Assertions.assertEquals("success", result.getMetadata().get("result"));
    }

    @Test
    public void test_11() {
        QueryResultValidator validator =
                new QueryResultValidator();

        ValidationResult result =
                validator.validate(" SUCCESS! ");

        Console.log("queryresult.punctuation.trim.success", String.valueOf(result));

        Assertions.assertTrue(result.isOk());
        Assertions.assertEquals("queryresult.contract.ok", result.getCode());
        Assertions.assertEquals("success", result.getMetadata().get("result"));
    }

    @Test
    public void test_12() {
        QueryResultValidator validator =
                new QueryResultValidator();

        ValidationResult result =
                validator.validate("FAIL.");

        Console.log("queryresult.punctuation.fail", String.valueOf(result));

        Assertions.assertTrue(result.isOk());
        Assertions.assertEquals("queryresult.contract.ok", result.getCode());
        Assertions.assertEquals("fail", result.getMetadata().get("result"));
    }

    @Test
    public void test_13() {
        QueryResultValidator validator =
                new QueryResultValidator();

        String normalized =
                QueryResultValidator.normalize("Success.");
        ValidationResult result =
                validator.validate("Success.");

        Console.log("queryresult.normalize.punctuation.success", normalized);
        Console.log("queryresult.validate.punctuation.success", String.valueOf(result));

        Assertions.assertEquals("success", normalized);
        Assertions.assertTrue(result.isOk());
        Assertions.assertEquals("queryresult.contract.ok", result.getCode());
        Assertions.assertEquals("success", result.getMetadata().get("result"));
    }

    @Test
    public void test_14() {
        QueryResultValidator validator =
                new QueryResultValidator();

        String normalized =
                QueryResultValidator.normalize("the result is success");
        ValidationResult result =
                validator.validate("the result is success");

        Console.log("queryresult.normalize.explanatory.success", normalized);
        Console.log("queryresult.validate.explanatory.success", String.valueOf(result));

        Assertions.assertEquals("the result is success", normalized);
        Assertions.assertFalse(result.isOk());
        Assertions.assertEquals("queryresult.contract.noise", result.getCode());
        Assertions.assertEquals("the result is success", result.getMetadata().get("result"));
    }

    @Test
    public void test_15() {
        QueryResultValidator validator =
                new QueryResultValidator();

        String normalized =
                QueryResultValidator.normalize("success fail");
        ValidationResult result =
                validator.validate("success fail");

        Console.log("queryresult.normalize.ambiguous.success.fail", normalized);
        Console.log("queryresult.validate.ambiguous.success.fail", String.valueOf(result));

        Assertions.assertEquals("success fail", normalized);
        Assertions.assertFalse(result.isOk());
        Assertions.assertEquals("queryresult.contract.noise", result.getCode());
        Assertions.assertEquals("success fail", result.getMetadata().get("result"));
    }

    @Test
    public void test_16() {
        QueryResultValidator validator =
                new QueryResultValidator();

        String normalized =
                QueryResultValidator.normalize("s.u.c.c.e.s.s");
        ValidationResult result =
                validator.validate("s.u.c.c.e.s.s");

        Console.log("queryresult.normalize.separated.letters", normalized);
        Console.log("queryresult.validate.separated.letters", String.valueOf(result));

        Assertions.assertEquals("s u c c e s s", normalized);
        Assertions.assertFalse(result.isOk());
        Assertions.assertEquals("queryresult.contract.noise", result.getCode());
        Assertions.assertEquals("s u c c e s s", result.getMetadata().get("result"));
    }

    @Test
    public void test_17() {
        QueryResultValidator validator =
                new QueryResultValidator();

        String normalized =
                QueryResultValidator.normalize("The inventory is available.");
        ValidationResult result =
                validator.validate("The inventory is available.");

        Console.log("queryresult.normalize.domain.available", normalized);
        Console.log("queryresult.validate.domain.available", String.valueOf(result));

        Assertions.assertEquals("the inventory is available", normalized);
        Assertions.assertTrue(normalized.contains("available"));
        Assertions.assertFalse(result.isOk());
        Assertions.assertEquals("queryresult.contract.noise", result.getCode());
        Assertions.assertEquals("the inventory is available", result.getMetadata().get("result"));
    }
}
