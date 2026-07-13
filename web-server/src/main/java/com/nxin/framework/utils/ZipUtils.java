package com.nxin.framework.utils;

import lombok.extern.slf4j.Slf4j;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.Base64;
import java.util.zip.GZIPInputStream;
import java.util.zip.GZIPOutputStream;

@Slf4j
public class ZipUtils {
    /**
     * 使用gzip压缩字符串
     *
     * @param str 要压缩的字符串
     * @return
     */
    public static String compress(String str) {
        ByteArrayOutputStream outputStream = new ByteArrayOutputStream();
        try (GZIPOutputStream gzip = new GZIPOutputStream(outputStream)) {
            gzip.write(str.getBytes());
        } catch (IOException e) {
            log.error(e.getMessage(), e);
            throw new RuntimeException(e);
        }
        return Base64.getEncoder().encodeToString(outputStream.toByteArray());
    }

    /**
     * 使用gzip解压缩
     *
     * @param compressedStr 压缩字符串
     * @return
     */
    public static String unCompress(String compressedStr) {
        if (compressedStr == null) {
            return null;
        }

        byte[] compressedBytes = Base64.getDecoder().decode(compressedStr);
        ByteArrayInputStream inputStream = new ByteArrayInputStream(compressedBytes);
        ByteArrayOutputStream outputStream = new ByteArrayOutputStream();
        try (GZIPInputStream gzipInputStream = new GZIPInputStream(inputStream)) {
            byte[] buffer = new byte[1024];
            int len;
            while ((len = gzipInputStream.read(buffer)) > 0) {
                outputStream.write(buffer, 0, len);
            }
        } catch (IOException e) {
            log.error(e.getMessage(), e);
            throw new RuntimeException(e);
        }
        return outputStream.toString();
    }

   public static void main(String[] args) {
        System.out.println(unCompress("H4sIAAAAAAAAA7VXW28bRRR+51es/IBAKklsNzeIQSh12lS5SKlphUhkjXeP10NnZ7azs45NlVfoS+GhhAgJkJCIBC+lTyA1VPkztRv+BWf2Yu84uzWyEvlhj+acmflmvu+cOV7zercl8TvbwgH28TuWtSaFUNpA0+utA2MWdWqlhZI1f3m0XLJ8IoErI8AhiliKKga10sWfZ4Pvfnjz/e/DJ38Pj18Mnz4vWW0hvVrp8buPQqE+4sSD2Pow/lyeEY/fiD968UCE0k5nlZcST/CIGQvdq2/V1xvWPrcQ6z6/YYUBSL2dtn0SBIdCRuOc2g/TcQkekQ+15YCvmvFEXwTaDLSNfsq04YkWZdGcAHr6Q7oITUYDiqgwimbCpbxJ/bGN+KNJtgSihByZ0FQ0hhD6OkaOzZEHKQIFESQFnPAY38be7vY+//Kw2Qopcyh3mwwcF+Rc0A8UeE197MC4Q0a+6q8L3sVxKvintqLd9DbbhAWQhHWJpKTFYA98RmzwkOfCWOiBHSqoE7uzyf1Q7YnDnCgmxMPQ35DCu6fA35mk3gApxeEW9ahKIhZS/mmgJG3hXolDyRCOShZIKSSqCk2tzEopFuNYr4Hqa0E29IkiiNugyFi/KGW8DwU9baZzo9m3QXigZN/SrgrqvI/fFfweUkd1aqWbiyWrA9TtqNgmQa3kJnNGSYErzcdAkiSZ10LOS5jzb4Znv108fzF4dTw1VTKxxt1RTtUGI27mihJPmwJztonvo05u4bZJxBcHaRIBdxoY3hDGTovG8jpoQ9M6EbViRNmCO1ShwIJ0k+Qc1JnglJEWmLk7/PnX12d/DZ6cGCt2gDggjUBdrYwY6PmEO5rky4e3O5ggSHcRnvLySqV6c2m5UlleXC3EJgWD5piLYmwca+rM2A7Gt9imKZGpEMAlypTC52aCQ1vdJyyES5LJB98Oua2ZMkJrZjpqgeevacR1dYjJ5ek//x6fm9JA+K6QfbNeY15zd+Ic3FWd+5klPygnLmLboSR2f3JcZwxROfiOjg7wF1eHalF12KAMSy8Wr2CW6rBYve7qMPj6x+HJ6eD85L3G3mf196cViIlw4259vG11J6vajBrxzYiKr76JvDo+4RslMnRHyVId1Xw3KJYLXjCCVqMXaix87WFstFzKb1H917QuFtH6QFKFxWpLuLPQurwQ03qlrGa6qCUDUNzcaI1a2E64oPS5LP2iZ0FmIUpgRD/L0fRcJBM4sop688fL4bOnr1/9NE1Lo0CzHcujo4DBhKWVIpZuhZ7Xb0jCZ0q+lKXK6jXRtDqNppVrpCnuhAcvn12c/zL89nQaWRPhJmX/u4MOsN+0laVXR8DW6O2w2tjBWUl7qUctVd7nd3c3d6xMz5l4KtbuDvrn8ApVZS5aQ3etD+7U9+ronYtC0fmJAVKgouRdQdMnada+VIIKJc8pVdOEaxalx5nuybiitHd428O2yXEwrbJHRfUtyY7yQmF6IG8tEoC+lVkSpFq+jtcp+2+wnJshlXGGaARXmiLZ3Su5u+st0+2rV7n72nz8T1mPZf9C/wcomDfpUg8AAA=="));
    }
}
