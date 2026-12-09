public class CarPathCalculator implements PathCalculator{
    @Override
    public Path calculate(String source, String destination) {
        System.out.println("Travelling via car");
        return new Path(5,2.5);

    }
}
