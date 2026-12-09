public class WalkPathCalculator implements PathCalculator{
    @Override
    public Path calculate(String source, String destination) {

        System.out.println("Travelling via walk");
        return new Path(6,3.4);
    }
}
