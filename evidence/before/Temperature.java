import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.regex.Pattern;

public final class Temperature {
    private static final Pattern NUMBER = Pattern.compile("[+-]?[0-9]{1,6}(\\.[0-9]{1,3})?");
    private static final BigDecimal MIN_CELSIUS = new BigDecimal("-273.15");
    private static final BigDecimal MIN_FAHRENHEIT = new BigDecimal("-459.67");
    private static final BigDecimal MAX_INPUT = BigDecimal.valueOf(1000);
    private static final BigDecimal OFFSET = BigDecimal.valueOf(32);
    private static final BigDecimal FIVE = BigDecimal.valueOf(5);
    private static final BigDecimal NINE = BigDecimal.valueOf(9);
    private static final int SCALE = 2;

    public static void main(String[] args) {
        System.exit(run(args));
    }

    private static int run(String[] args) {
        if (args.length != 2) {
            return error("ARGS");
        }

        String direction = args[0];
        boolean fromCelsius = direction.equals("C2F");
        if (!fromCelsius && !direction.equals("F2C")) {
            return error("UNIT");
        }

        String text = args[1];
        if (!NUMBER.matcher(text).matches()) {
            return error("NUMBER");
        }

        BigDecimal input = new BigDecimal(text);
        BigDecimal minimum = fromCelsius ? MIN_CELSIUS : MIN_FAHRENHEIT;
        if (input.compareTo(minimum) <= 0 || input.compareTo(MAX_INPUT) > 0) {
            return error("RANGE");
        }

        BigDecimal result = fromCelsius ? toFahrenheit(input) : toCelsius(input);
        String unit = fromCelsius ? "F" : "C";
        System.out.println(result.toPlainString() + " " + unit);
        return 0;
    }

    private static BigDecimal toFahrenheit(BigDecimal celsius) {
        BigDecimal fahrenheit = celsius.multiply(NINE).divide(FIVE).add(OFFSET);
        return fahrenheit.setScale(SCALE, RoundingMode.HALF_UP);
    }

    private static BigDecimal toCelsius(BigDecimal fahrenheit) {
        BigDecimal numerator = fahrenheit.subtract(OFFSET).multiply(FIVE);
        return numerator.divide(NINE, SCALE, RoundingMode.HALF_UP);
    }

    private static int error(String reason) {
        System.out.println("ERR " + reason);
        return 2;
    }
}
