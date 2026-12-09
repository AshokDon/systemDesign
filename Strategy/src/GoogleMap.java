public class GoogleMap {

    private PathCalculator pathCalculator;

    public GoogleMap(String mode) {
        this.pathCalculator = PathCalculatorFactory.getPathCalculator(mode); // using factory
    }

    public Path calculatePath(String source, String destination){
        return pathCalculator.calculate(source,destination); // using strategy 
    }
}


//LLD -> friday > 45 9:10 to 10:30 

