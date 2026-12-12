module OmegaY.Fam.Tree.Family (familyNotations) where
import OmegaY.Notation.Types (Notation, textNotation)
import qualified OmegaY.Fam.Tree.Tbm as Tbm
import qualified OmegaY.Fam.Tree.Tupms as Tupms
import qualified OmegaY.Fam.Tree.Btbm as Btbm

familyNotations :: [Notation]
familyNotations =
  [ textNotation "tbm" "TBM transfinite Bashicu matrix" [] Tbm.expandText ""
  , textNotation "tupms" "TUPMS transfinite UPMS" [] Tupms.expandText ""
  , textNotation "btbm" "BTBM Bubby3 transfinite Bashicu matrix" [] Btbm.btbmExpandText ""
  , textNotation "btbm-weak" "BTBM-weak weak Bubby3 transfinite Bashicu matrix" [] Btbm.btbwExpandText ""
  , textNotation "bbm" "BBM branch Bashicu matrix" [] Btbm.bbmExpandText ""
  ]
