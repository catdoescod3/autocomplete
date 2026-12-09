public record WindowDim(int width, int height) 
{
    @Override
    public boolean equals(Object o)
    {
        if (!(o instanceof WindowDim))
        {
            return false;
        }

        WindowDim other = (WindowDim) o;
        return this.width == other.width && this.height == other.height;
    }
}
